package bo.resolve.pruebagemmaembeding2.data

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.sqrt

/**
 * Operaciones vectoriales para embeddings serializados en Little-Endian y normalizados L2.
 */
object VectorMath {

    fun floatArrayToBytes(array: FloatArray): ByteArray {
        val buffer = ByteBuffer.allocate(array.size * Float.SIZE_BYTES).order(ByteOrder.LITTLE_ENDIAN)
        array.forEach { buffer.putFloat(it) }
        return buffer.array()
    }

    fun bytesToFloatArray(bytes: ByteArray): FloatArray {
        val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        return FloatArray(bytes.size / Float.SIZE_BYTES) { buffer.float }
    }

    fun l2Normalize(vec: FloatArray): FloatArray {
        var sumSq = 0f
        for (v in vec) sumSq += v * v
        val norm = sqrt(sumSq).coerceAtLeast(1e-12f)
        return FloatArray(vec.size) { i -> vec[i] / norm }
    }

    /**
     * Calcula la similitud del coseno asumiendo que ambos vectores ya tienen norma L2 = 1.
     */
    fun cosineSimilarity(a: FloatArray, b: FloatArray): Float {
        if (a.size != b.size || a.isEmpty()) return 0f
        var dot = 0f
        for (i in a.indices) dot += a[i] * b[i]
        return dot
    }

    fun updateRunningCentroid(
        oldCentroid: FloatArray,
        newVec: FloatArray,
        oldCount: Int
    ): FloatArray {
        if (oldCentroid.size != newVec.size) return l2Normalize(newVec)
        val updated = FloatArray(oldCentroid.size) { i ->
            (oldCentroid[i] * oldCount + newVec[i]) / (oldCount + 1)
        }
        return l2Normalize(updated)
    }
}
