package bo.resolve.pruebagemmaembeding2.domain

import bo.resolve.pruebagemmaembeding2.data.ClusterEntity
import bo.resolve.pruebagemmaembeding2.data.DetectedSubjectEntity
import bo.resolve.pruebagemmaembeding2.data.GalleryDao
import bo.resolve.pruebagemmaembeding2.data.VectorMath
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Agrupa rostros (y futuras mascotas) de forma incremental comparando contra
 * los centroides almacenados en Room mediante similitud del coseno.
 */
class SubjectClusterManager(private val dao: GalleryDao) {

    companion object {
        const val TYPE_PERSON = "PERSON"
        const val TYPE_PET = "PET"
        private const val PERSON_SIMILARITY_THRESHOLD = 0.68f
        private const val PET_SIMILARITY_THRESHOLD = 0.74f
    }

    private val clusterMutex = Mutex()

    suspend fun assignToCluster(
        mediaId: Long,
        mediaUri: String,
        type: String,
        embedding: FloatArray
    ): Long = clusterMutex.withLock {
        val normalizedEmbedding = VectorMath.l2Normalize(embedding)
        val threshold = if (type == TYPE_PERSON) {
            PERSON_SIMILARITY_THRESHOLD
        } else {
            PET_SIMILARITY_THRESHOLD
        }
        val existingClusters = dao.getClustersSnapshot(type)

        var bestCluster: ClusterEntity? = null
        var bestScore = -1f

        for (cluster in existingClusters) {
            val centroid = VectorMath.bytesToFloatArray(cluster.centroidEmbedding)
            val sim = VectorMath.cosineSimilarity(normalizedEmbedding, centroid)
            if (sim > bestScore) {
                bestScore = sim
                bestCluster = cluster
            }
        }

        val targetClusterId: Long = if (bestCluster != null && bestScore >= threshold) {
            val oldCentroid = VectorMath.bytesToFloatArray(bestCluster.centroidEmbedding)
            val updatedCentroid = VectorMath.updateRunningCentroid(
                oldCentroid = oldCentroid,
                newVec = normalizedEmbedding,
                oldCount = bestCluster.itemCount
            )
            dao.updateCluster(
                bestCluster.copy(
                    centroidEmbedding = VectorMath.floatArrayToBytes(updatedCentroid),
                    itemCount = bestCluster.itemCount + 1
                )
            )
            bestCluster.clusterId
        } else {
            val prefix = if (type == TYPE_PERSON) "Persona" else "Mascota"
            dao.insertCluster(
                ClusterEntity(
                    type = type,
                    label = "$prefix ${existingClusters.size + 1}",
                    coverUri = mediaUri,
                    centroidEmbedding = VectorMath.floatArrayToBytes(normalizedEmbedding),
                    itemCount = 1
                )
            )
        }

        dao.insertDetectedSubject(
            DetectedSubjectEntity(
                mediaId = mediaId,
                clusterId = targetClusterId,
                type = type,
                embedding = VectorMath.floatArrayToBytes(normalizedEmbedding)
            )
        )

        targetClusterId
    }
}
