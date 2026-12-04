package bo.resolve.pruebagemmaembeding2.worker

import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.provider.MediaStore
import androidx.exifinterface.media.ExifInterface
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import bo.resolve.pruebagemmaembeding2.ai.OnDeviceAiEngine
import bo.resolve.pruebagemmaembeding2.data.GalleryDatabase
import bo.resolve.pruebagemmaembeding2.data.MediaEntity
import bo.resolve.pruebagemmaembeding2.data.VectorMath
import bo.resolve.pruebagemmaembeding2.domain.SubjectClusterManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Escanea imágenes nuevas de MediaStore, las decodifica con submuestreo seguro y
 * orientación EXIF corregida, y ejecuta el pipeline multimodal on-device.
 */
class GalleryIndexerWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    companion object {
        const val KEY_SELECTED_BUCKET_IDS = "selected_bucket_ids"
        const val KEY_STAGE = "stage"
        const val KEY_PROCESSED = "processed"
        const val KEY_TOTAL = "total"
        const val STAGE_INITIALIZING = "INITIALIZING"
        const val STAGE_INDEXING = "INDEXING"
        const val STAGE_DONE = "DONE"
        private const val MAX_IMAGE_SIDE = 512
    }

    private data class PendingMediaItem(
        val id: Long,
        val uri: Uri,
        val displayName: String,
        val bucketName: String,
        val dateAdded: Long
    )

    override suspend fun doWork(): Result {
        val dao = GalleryDatabase.getInstance(applicationContext).dao()
        val aiEngine = OnDeviceAiEngine.getInstance(applicationContext)
        val clusterManager = SubjectClusterManager(dao)

        val selectedBuckets = inputData.getLongArray(KEY_SELECTED_BUCKET_IDS)
            ?.takeIf { it.isNotEmpty() }
            ?.toHashSet()
            ?: return Result.success(
                workDataOf(
                    KEY_STAGE to STAGE_DONE,
                    KEY_PROCESSED to 0,
                    KEY_TOTAL to 0
                )
            )

        val pendingItems = queryPendingMediaItems(
            indexedIds = dao.getAllIndexedIds().toHashSet(),
            selectedBucketIds = selectedBuckets
        )
        if (pendingItems.isEmpty()) {
            return Result.success(
                workDataOf(
                    KEY_STAGE to STAGE_DONE,
                    KEY_PROCESSED to 0,
                    KEY_TOTAL to 0
                )
            )
        }

        setProgress(
            workDataOf(
                KEY_STAGE to STAGE_INITIALIZING,
                KEY_PROCESSED to 0,
                KEY_TOTAL to pendingItems.size
            )
        )
        aiEngine.ensureInitialized()

        var processedCount = 0
        for (item in pendingItems) {
            if (isStopped) break

            try {
                val bitmap = loadSampledOrientedBitmap(item.uri, MAX_IMAGE_SIDE)
                if (bitmap != null) {
                    val analysis = try {
                        aiEngine.analyzeImage(bitmap, item.bucketName)
                    } finally {
                        if (!bitmap.isRecycled) bitmap.recycle()
                    }

                    dao.insertMedia(
                        MediaEntity(
                            mediaStoreId = item.id,
                            uri = item.uri.toString(),
                            displayName = item.displayName,
                            bucketName = item.bucketName,
                            dateAdded = item.dateAdded,
                            isScreenshot = analysis.isScreenshot,
                            ocrText = analysis.ocrText,
                            categories = analysis.categories.joinToString(", "),
                            imageEmbedding = VectorMath.floatArrayToBytes(analysis.imageEmbedding)
                        )
                    )

                    analysis.faceEmbeddings.forEach { faceVec ->
                        clusterManager.assignToCluster(
                            mediaId = item.id,
                            mediaUri = item.uri.toString(),
                            type = SubjectClusterManager.TYPE_PERSON,
                            embedding = faceVec
                        )
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                // Evita abortar todo el lote si un archivo de galería está corrupto o fue eliminado.
            }

            processedCount++
            setProgress(
                workDataOf(
                    KEY_STAGE to STAGE_INDEXING,
                    KEY_PROCESSED to processedCount,
                    KEY_TOTAL to pendingItems.size
                )
            )
        }

        return Result.success(
            workDataOf(
                KEY_STAGE to STAGE_DONE,
                KEY_PROCESSED to processedCount,
                KEY_TOTAL to pendingItems.size
            )
        )
    }

    private suspend fun queryPendingMediaItems(
        indexedIds: Set<Long>,
        selectedBucketIds: Set<Long>?
    ): List<PendingMediaItem> =
        withContext(Dispatchers.IO) {
            val result = mutableListOf<PendingMediaItem>()
            val projection = arrayOf(
                MediaStore.Images.Media._ID,
                MediaStore.Images.Media.DISPLAY_NAME,
                MediaStore.Images.Media.BUCKET_ID,
                MediaStore.Images.Media.BUCKET_DISPLAY_NAME,
                MediaStore.Images.Media.DATE_ADDED
            )

            applicationContext.contentResolver.query(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                projection,
                null,
                null,
                "${MediaStore.Images.Media.DATE_ADDED} DESC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
                val bucketIdCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.BUCKET_ID)
                val bucketCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.BUCKET_DISPLAY_NAME)
                val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_ADDED)

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    if (id in indexedIds) continue

                    val bucketId = cursor.getLong(bucketIdCol)
                    if (selectedBucketIds != null && bucketId !in selectedBucketIds) continue

                    val uri = ContentUris.withAppendedId(
                        MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                        id
                    )
                    val name = cursor.getString(nameCol) ?: "img_$id"
                    val bucket = cursor.getString(bucketCol) ?: ""
                    val dateAdded = cursor.getLong(dateCol)

                    result.add(PendingMediaItem(id, uri, name, bucket, dateAdded))
                }
            }
            result
        }

    private suspend fun loadSampledOrientedBitmap(uri: Uri, maxSide: Int): Bitmap? =
        withContext(Dispatchers.IO) {
            val resolver = applicationContext.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withContext null

            var sampleSize = 1
            while (bounds.outWidth / sampleSize > maxSide || bounds.outHeight / sampleSize > maxSide) {
                sampleSize *= 2
            }

            val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = resolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, decodeOptions)
            } ?: return@withContext null

            val orientation = resolver.openInputStream(uri)?.use { stream ->
                runCatching {
                    ExifInterface(stream).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    )
                }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
            } ?: ExifInterface.ORIENTATION_NORMAL

            applyExifOrientation(decoded, orientation)
        }

    private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.preScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.preScale(-1f, 1f)
            }
            else -> return bitmap
        }

        val transformed = Bitmap.createBitmap(
            bitmap,
            0,
            0,
            bitmap.width,
            bitmap.height,
            matrix,
            true
        )
        if (transformed !== bitmap && !bitmap.isRecycled) {
            bitmap.recycle()
        }
        return transformed
    }
}
