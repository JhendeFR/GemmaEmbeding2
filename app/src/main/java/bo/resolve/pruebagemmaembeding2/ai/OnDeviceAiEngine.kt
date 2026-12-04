package bo.resolve.pruebagemmaembeding2.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Rect
import bo.resolve.pruebagemmaembeding2.data.VectorMath
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.EmbeddingEngine
import com.google.ai.edge.litertlm.EmbeddingEngineConfig
import com.google.ai.edge.litertlm.EmbeddingOptions
import com.google.ai.edge.litertlm.InputData
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.google.mlkit.vision.label.ImageLabeling
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.tensorflow.lite.Interpreter
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.MappedByteBuffer
import java.nio.channels.FileChannel
import kotlin.math.max

data class ImageAnalysisResult(
    val isScreenshot: Boolean,
    val ocrText: String,
    val categories: List<String>,
    val imageEmbedding: FloatArray,
    val faceEmbeddings: List<FloatArray>,
    val petEmbeddings: List<FloatArray> = emptyList()
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ImageAnalysisResult) return false
        return isScreenshot == other.isScreenshot &&
            ocrText == other.ocrText &&
            categories == other.categories &&
            imageEmbedding.contentEquals(other.imageEmbedding) &&
            faceEmbeddings.size == other.faceEmbeddings.size &&
            faceEmbeddings.zip(other.faceEmbeddings).all { (a, b) -> a.contentEquals(b) } &&
            petEmbeddings.size == other.petEmbeddings.size &&
            petEmbeddings.zip(other.petEmbeddings).all { (a, b) -> a.contentEquals(b) }
    }

    override fun hashCode(): Int {
        var result = isScreenshot.hashCode()
        result = 31 * result + ocrText.hashCode()
        result = 31 * result + categories.hashCode()
        result = 31 * result + imageEmbedding.contentHashCode()
        result = 31 * result + faceEmbeddings.sumOf { it.contentHashCode() }
        result = 31 * result + petEmbeddings.sumOf { it.contentHashCode() }
        return result
    }
}

/**
 * Motor multimodal 100% on-device compartido como Singleton para evitar duplicar
 * cientos de megabytes de pesos entre la UI y el Worker de indexación.
 */
class OnDeviceAiEngine private constructor(context: Context) {

    companion object {
        const val MRL_DIM = 256
        const val FACE_DIM = 128
        const val FACE_INPUT_SIZE = 112
        const val VISION_TOKENS_PER_IMAGE = 70
        private const val GEMMA_ASSET_NAME = "embeddinggemma-2-text-vision-440m.litertlm"
        private const val FACENET_ASSET_NAME = "mobile_facenet.tflite"
        private const val SEARCH_QUERY_PREFIX = "task: search result | query: "

        @Volatile
        private var INSTANCE: OnDeviceAiEngine? = null

        fun getInstance(context: Context): OnDeviceAiEngine =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: OnDeviceAiEngine(context.applicationContext).also { INSTANCE = it }
            }
    }

    private val appContext = context.applicationContext
    private val initMutex = Mutex()
    private val gemmaMutex = Mutex()
    private val faceMutex = Mutex()

    @Volatile
    private var embeddingEngine: EmbeddingEngine? = null

    @Volatile
    private var faceInterpreter: Interpreter? = null

    private val textRecognizer by lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }

    private val imageLabeler by lazy {
        ImageLabeling.getClient(
            ImageLabelerOptions.Builder()
                .setConfidenceThreshold(0.65f)
                .build()
        )
    }

    private val faceDetector by lazy {
        FaceDetection.getClient(
            FaceDetectorOptions.Builder()
                .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
                .setMinFaceSize(0.15f)
                .build()
        )
    }

    suspend fun ensureInitialized() {
        if (embeddingEngine != null && faceInterpreter != null) return
        initMutex.withLock {
            withContext(Dispatchers.IO) {
                if (embeddingEngine == null) {
                    val modelFile = ModelAssetExtractor.ensureAssetExtracted(
                        context = appContext,
                        assetName = GEMMA_ASSET_NAME
                    )
                    val cacheDir = File(appContext.cacheDir, "litertlm_cache").apply { mkdirs() }
                    val config = EmbeddingEngineConfig(
                        modelPath = modelFile.absolutePath,
                        backend = Backend.CPU(threadCount = 4),
                        visionBackend = Backend.CPU(threadCount = 4),
                        cacheDir = cacheDir.absolutePath
                    )
                    val engine = EmbeddingEngine(config)
                    engine.initialize()
                    embeddingEngine = engine
                }

                if (faceInterpreter == null) {
                    val modelBuffer = loadAssetMappedBuffer(FACENET_ASSET_NAME)
                    val options = Interpreter.Options().apply { setNumThreads(4) }
                    faceInterpreter = Interpreter(modelBuffer, options)
                }
            }
        }
    }

    suspend fun analyzeImage(bitmap: Bitmap, bucketName: String): ImageAnalysisResult {
        ensureInitialized()
        val inputImage = InputImage.fromBitmap(bitmap, 0)

        // 1. OCR y detección de capturas de pantalla
        val ocrResult = textRecognizer.process(inputImage).await()
        val extractedText = ocrResult.text.trim()
        val isScreenshot = detectIfScreenshot(bitmap, bucketName, extractedText)

        // 2. Categorización automática con ML Kit Image Labeling
        val labels = imageLabeler.process(inputImage).await()
            .map { it.text }
            .distinct()
            .take(5)

        // 3. Embedding semántico visual (EmbeddingGemma 2 via LiteRT-LM)
        val globalEmbedding = encodeImageWithGemma(bitmap)

        // 4. Detección y extracción biométrica de rostros humanos (MobileFaceNet NCHW)
        val faces = faceDetector.process(inputImage).await()
        val faceVecs = faces.mapNotNull { face ->
            cropSquareWithMargin(bitmap, face.boundingBox, marginRatio = 0.2f)?.let { crop ->
                try {
                    encodeFace(crop)
                } finally {
                    if (crop !== bitmap && !crop.isRecycled) crop.recycle()
                }
            }
        }

        return ImageAnalysisResult(
            isScreenshot = isScreenshot,
            ocrText = extractedText,
            categories = labels,
            imageEmbedding = globalEmbedding,
            faceEmbeddings = faceVecs,
            petEmbeddings = emptyList()
        )
    }

    suspend fun encodeImageWithGemma(bitmap: Bitmap): FloatArray {
        ensureInitialized()
        val jpegBytes = withContext(Dispatchers.Default) {
            ByteArrayOutputStream().use { stream ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 90, stream)
                stream.toByteArray()
            }
        }

        val raw = gemmaMutex.withLock {
            withContext(Dispatchers.Default) {
                val engine = checkNotNull(embeddingEngine) { "EmbeddingEngine no inicializado" }
                engine.computeEmbedding(
                    listOf(InputData.Image(jpegBytes)),
                    EmbeddingOptions(
                        normalize = true,
                        outputSize = MRL_DIM,
                        visionTokensPerImage = VISION_TOKENS_PER_IMAGE
                    )
                ).embedding
            }
        }
        return normalizeAndTruncateMrl(raw)
    }

    suspend fun encodeTextWithGemma(query: String): FloatArray {
        ensureInitialized()
        val cleanQuery = query.trim()
        val formattedPrompt = "$SEARCH_QUERY_PREFIX$cleanQuery"

        val raw = gemmaMutex.withLock {
            withContext(Dispatchers.Default) {
                val engine = checkNotNull(embeddingEngine) { "EmbeddingEngine no inicializado" }
                engine.computeEmbedding(
                    listOf(InputData.Text(formattedPrompt)),
                    EmbeddingOptions(
                        normalize = true,
                        outputSize = MRL_DIM
                    )
                ).embedding
            }
        }
        return normalizeAndTruncateMrl(raw)
    }

    private suspend fun encodeFace(faceBitmap: Bitmap): FloatArray {
        val scaled = Bitmap.createScaledBitmap(faceBitmap, FACE_INPUT_SIZE, FACE_INPUT_SIZE, true)
        val inputBuffer = try {
            bitmapToNchwFloatBuffer(scaled, FACE_INPUT_SIZE)
        } finally {
            if (scaled !== faceBitmap && !scaled.isRecycled) scaled.recycle()
        }

        return faceMutex.withLock {
            withContext(Dispatchers.Default) {
                val interpreter = checkNotNull(faceInterpreter) { "FaceInterpreter no inicializado" }
                val rawEmbedding = if (interpreter.inputTensorCount >= 2) {
                    val secondBuffer = inputBuffer.duplicate().apply { rewind() }
                    inputBuffer.rewind()
                    val outputPair = Array(2) { FloatArray(FACE_DIM) }
                    interpreter.runForMultipleInputsOutputs(
                        arrayOf<Any>(inputBuffer, secondBuffer),
                        mapOf(0 to outputPair)
                    )
                    outputPair[0]
                } else {
                    inputBuffer.rewind()
                    val outputSingle = Array(1) { FloatArray(FACE_DIM) }
                    interpreter.run(inputBuffer, outputSingle)
                    outputSingle[0]
                }
                VectorMath.l2Normalize(rawEmbedding)
            }
        }
    }

    private fun normalizeAndTruncateMrl(raw: FloatArray): FloatArray {
        val truncated = if (raw.size > MRL_DIM) raw.copyOf(MRL_DIM) else raw
        return VectorMath.l2Normalize(truncated)
    }

    private fun detectIfScreenshot(bitmap: Bitmap, bucket: String, ocrText: String): Boolean {
        if (bucket.contains("screenshot", ignoreCase = true) ||
            bucket.contains("captura", ignoreCase = true)
        ) {
            return true
        }
        val aspectRatio = bitmap.height.toFloat() / bitmap.width.coerceAtLeast(1)
        val isScreenRatio = aspectRatio in 1.75f..2.35f
        return isScreenRatio && ocrText.length >= 35
    }

    /**
     * Convierte un bitmap al formato esperado por mobile_facenet.tflite:
     * shape [1, 3, 112, 112] (NCHW) y rango [0.0f, 1.0f].
     */
    private fun bitmapToNchwFloatBuffer(bitmap: Bitmap, size: Int): ByteBuffer {
        val planeSize = size * size
        val buffer = ByteBuffer.allocateDirect(3 * planeSize * Float.SIZE_BYTES)
            .order(ByteOrder.nativeOrder())
        val pixels = IntArray(planeSize)
        bitmap.getPixels(pixels, 0, size, 0, 0, size, size)

        // Canal R
        for (i in 0 until planeSize) {
            buffer.putFloat(((pixels[i] shr 16) and 0xFF) / 255.0f)
        }
        // Canal G
        for (i in 0 until planeSize) {
            buffer.putFloat(((pixels[i] shr 8) and 0xFF) / 255.0f)
        }
        // Canal B
        for (i in 0 until planeSize) {
            buffer.putFloat((pixels[i] and 0xFF) / 255.0f)
        }

        buffer.rewind()
        return buffer
    }

    private fun cropSquareWithMargin(source: Bitmap, box: Rect, marginRatio: Float): Bitmap? {
        val baseSide = max(box.width(), box.height())
        if (baseSide < 24) return null

        val paddedSide = (baseSide * (1f + marginRatio * 2f)).toInt()
        val centerX = box.centerX()
        val centerY = box.centerY()

        val left = (centerX - paddedSide / 2).coerceIn(0, source.width - 1)
        val top = (centerY - paddedSide / 2).coerceIn(0, source.height - 1)
        val right = (centerX + paddedSide / 2).coerceIn(left + 1, source.width)
        val bottom = (centerY + paddedSide / 2).coerceIn(top + 1, source.height)

        val width = right - left
        val height = bottom - top
        if (width < 24 || height < 24) return null
        return Bitmap.createBitmap(source, left, top, width, height)
    }

    private fun loadAssetMappedBuffer(assetName: String): MappedByteBuffer {
        appContext.assets.openFd(assetName).use { afd ->
            FileInputStream(afd.fileDescriptor).use { fis ->
                return fis.channel.map(
                    FileChannel.MapMode.READ_ONLY,
                    afd.startOffset,
                    afd.declaredLength
                )
            }
        }
    }

    fun close() {
        runCatching { embeddingEngine?.close() }
        embeddingEngine = null
        runCatching { faceInterpreter?.close() }
        faceInterpreter = null
    }
}
