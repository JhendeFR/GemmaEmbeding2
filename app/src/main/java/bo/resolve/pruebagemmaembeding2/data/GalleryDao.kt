package bo.resolve.pruebagemmaembeding2.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface GalleryDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMedia(media: MediaEntity)

    @Query("SELECT mediaStoreId FROM media_items")
    suspend fun getAllIndexedIds(): List<Long>

    @Query("SELECT COUNT(*) FROM media_items")
    fun observeIndexedCount(): Flow<Int>

    @Query("SELECT * FROM media_items ORDER BY dateAdded DESC")
    fun observeAllMedia(): Flow<List<MediaEntity>>

    @Query("SELECT * FROM media_items")
    suspend fun getAllMediaSnapshot(): List<MediaEntity>

    @Query("SELECT * FROM media_items WHERE isScreenshot = 1 ORDER BY dateAdded DESC")
    fun observeScreenshots(): Flow<List<MediaEntity>>

    @Query(
        """
        SELECT media_items.* FROM media_items
        JOIN media_fts ON media_items.rowid = media_fts.docid
        WHERE media_fts MATCH :ftsQuery
        """
    )
    suspend fun searchByFts(ftsQuery: String): List<MediaEntity>

    @Query("SELECT * FROM subject_clusters WHERE type = :type ORDER BY itemCount DESC")
    fun observeClustersByType(type: String): Flow<List<ClusterEntity>>

    @Query("SELECT * FROM subject_clusters WHERE type = :type")
    suspend fun getClustersSnapshot(type: String): List<ClusterEntity>

    @Insert
    suspend fun insertCluster(cluster: ClusterEntity): Long

    @Update
    suspend fun updateCluster(cluster: ClusterEntity)

    @Insert
    suspend fun insertDetectedSubject(subject: DetectedSubjectEntity)

    @Query(
        """
        SELECT DISTINCT m.* FROM media_items m
        INNER JOIN detected_subjects ds ON m.mediaStoreId = ds.mediaId
        WHERE ds.clusterId = :clusterId
        ORDER BY m.dateAdded DESC
        """
    )
    fun observeMediaByCluster(clusterId: Long): Flow<List<MediaEntity>>
}
