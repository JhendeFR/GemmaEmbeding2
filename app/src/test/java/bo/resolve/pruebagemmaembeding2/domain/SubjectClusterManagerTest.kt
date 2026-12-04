package bo.resolve.pruebagemmaembeding2.domain

import bo.resolve.pruebagemmaembeding2.data.ClusterEntity
import bo.resolve.pruebagemmaembeding2.data.DetectedSubjectEntity
import bo.resolve.pruebagemmaembeding2.data.GalleryDao
import bo.resolve.pruebagemmaembeding2.data.MediaEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class SubjectClusterManagerTest {

    private class FakeGalleryDao : GalleryDao {
        private var nextClusterId = 1L
        val clusters = mutableListOf<ClusterEntity>()
        val subjects = mutableListOf<DetectedSubjectEntity>()

        override suspend fun insertMedia(media: MediaEntity) = Unit
        override suspend fun getAllIndexedIds(): List<Long> = emptyList()
        override fun observeIndexedCount(): Flow<Int> = flowOf(0)
        override fun observeAllMedia(): Flow<List<MediaEntity>> = flowOf(emptyList())
        override suspend fun getAllMediaSnapshot(): List<MediaEntity> = emptyList()
        override fun observeScreenshots(): Flow<List<MediaEntity>> = flowOf(emptyList())
        override suspend fun searchByFts(ftsQuery: String): List<MediaEntity> = emptyList()
        override fun observeClustersByType(type: String): Flow<List<ClusterEntity>> = flowOf(emptyList())
        override suspend fun getClustersSnapshot(type: String): List<ClusterEntity> =
            clusters.filter { it.type == type }

        override suspend fun insertCluster(cluster: ClusterEntity): Long {
            val assigned = cluster.copy(clusterId = nextClusterId++)
            clusters.add(assigned)
            return assigned.clusterId
        }

        override suspend fun updateCluster(cluster: ClusterEntity) {
            val index = clusters.indexOfFirst { it.clusterId == cluster.clusterId }
            if (index >= 0) clusters[index] = cluster
        }

        override suspend fun insertDetectedSubject(subject: DetectedSubjectEntity) {
            subjects.add(subject)
        }

        override fun observeMediaByCluster(clusterId: Long): Flow<List<MediaEntity>> = flowOf(emptyList())
    }

    @Test
    fun similarEmbeddingsJoinSameClusterAndDissimilarCreateNewCluster() = runBlocking {
        val fakeDao = FakeGalleryDao()
        val manager = SubjectClusterManager(fakeDao)

        val personA1 = floatArrayOf(1f, 0f, 0f, 0f)
        val personA2 = floatArrayOf(0.98f, 0.1f, 0f, 0f)
        val personB1 = floatArrayOf(0f, 0f, 1f, 0f)

        val cA1 = manager.assignToCluster(10L, "content://10", SubjectClusterManager.TYPE_PERSON, personA1)
        val cA2 = manager.assignToCluster(11L, "content://11", SubjectClusterManager.TYPE_PERSON, personA2)
        val cB1 = manager.assignToCluster(12L, "content://12", SubjectClusterManager.TYPE_PERSON, personB1)

        assertEquals(cA1, cA2)
        assertNotEquals(cA1, cB1)
        assertEquals(2, fakeDao.clusters.size)
        assertEquals(2, fakeDao.clusters.first { it.clusterId == cA1 }.itemCount)
        assertEquals("Persona 1", fakeDao.clusters.first { it.clusterId == cA1 }.label)
        assertEquals("Persona 2", fakeDao.clusters.first { it.clusterId == cB1 }.label)
        assertEquals(3, fakeDao.subjects.size)
    }
}
