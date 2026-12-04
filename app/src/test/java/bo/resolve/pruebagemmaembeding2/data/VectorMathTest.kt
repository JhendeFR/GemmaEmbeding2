package bo.resolve.pruebagemmaembeding2.data

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.math.sqrt

class VectorMathTest {

    @Test
    fun floatBytesRoundTripPreservesValues() {
        val original = floatArrayOf(0.25f, -0.5f, 1.75f, 0f)
        val restored = VectorMath.bytesToFloatArray(VectorMath.floatArrayToBytes(original))
        assertArrayEquals(original, restored, 1e-6f)
    }

    @Test
    fun l2NormalizeProducesUnitVector() {
        val normalized = VectorMath.l2Normalize(floatArrayOf(3f, 4f))
        val norm = sqrt(normalized[0] * normalized[0] + normalized[1] * normalized[1])
        assertEquals(1f, norm, 1e-5f)
        assertEquals(0.6f, normalized[0], 1e-5f)
        assertEquals(0.8f, normalized[1], 1e-5f)
    }

    @Test
    fun cosineSimilarityMatchesExpectedAngles() {
        val a = VectorMath.l2Normalize(floatArrayOf(1f, 0f))
        val b = VectorMath.l2Normalize(floatArrayOf(0f, 1f))
        assertEquals(1f, VectorMath.cosineSimilarity(a, a), 1e-5f)
        assertEquals(0f, VectorMath.cosineSimilarity(a, b), 1e-5f)
    }

    @Test
    fun updateRunningCentroidAveragesAndNormalizes() {
        val c1 = VectorMath.l2Normalize(floatArrayOf(1f, 0f))
        val v2 = VectorMath.l2Normalize(floatArrayOf(0f, 1f))
        val updated = VectorMath.updateRunningCentroid(c1, v2, oldCount = 1)
        val expected = 1f / sqrt(2f)
        assertEquals(expected, updated[0], 1e-5f)
        assertEquals(expected, updated[1], 1e-5f)
    }
}
