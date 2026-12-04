package bo.resolve.pruebagemmaembeding2.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Fts4
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Representa una imagen indexada desde MediaStore con sus metadatos,
 * texto OCR, etiquetas y embedding visual MRL de 256 dimensiones.
 */
@Entity(tableName = "media_items")
data class MediaEntity(
    @PrimaryKey val mediaStoreId: Long,
    val uri: String,
    val displayName: String,
    val bucketName: String,
    val dateAdded: Long,
    val isScreenshot: Boolean,
    val ocrText: String,
    val categories: String,
    val imageEmbedding: ByteArray
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is MediaEntity) return false
        return mediaStoreId == other.mediaStoreId &&
            uri == other.uri &&
            displayName == other.displayName &&
            bucketName == other.bucketName &&
            dateAdded == other.dateAdded &&
            isScreenshot == other.isScreenshot &&
            ocrText == other.ocrText &&
            categories == other.categories &&
            imageEmbedding.contentEquals(other.imageEmbedding)
    }

    override fun hashCode(): Int {
        var result = mediaStoreId.hashCode()
        result = 31 * result + uri.hashCode()
        result = 31 * result + displayName.hashCode()
        result = 31 * result + bucketName.hashCode()
        result = 31 * result + dateAdded.hashCode()
        result = 31 * result + isScreenshot.hashCode()
        result = 31 * result + ocrText.hashCode()
        result = 31 * result + categories.hashCode()
        result = 31 * result + imageEmbedding.contentHashCode()
        return result
    }
}

/**
 * Tabla virtual FTS4 respaldada por [MediaEntity] para búsqueda léxica rápida.
 */
@Fts4(contentEntity = MediaEntity::class)
@Entity(tableName = "media_fts")
data class MediaFtsEntity(
    val displayName: String,
    val ocrText: String,
    val categories: String
)

/**
 * Clúster incremental de personas o mascotas identificadas en la galería.
 */
@Entity(tableName = "subject_clusters")
data class ClusterEntity(
    @PrimaryKey(autoGenerate = true) val clusterId: Long = 0,
    val type: String, // "PERSON" o "PET"
    val label: String,
    val coverUri: String,
    val centroidEmbedding: ByteArray,
    val itemCount: Int
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ClusterEntity) return false
        return clusterId == other.clusterId &&
            type == other.type &&
            label == other.label &&
            coverUri == other.coverUri &&
            centroidEmbedding.contentEquals(other.centroidEmbedding) &&
            itemCount == other.itemCount
    }

    override fun hashCode(): Int {
        var result = clusterId.hashCode()
        result = 31 * result + type.hashCode()
        result = 31 * result + label.hashCode()
        result = 31 * result + coverUri.hashCode()
        result = 31 * result + centroidEmbedding.contentHashCode()
        result = 31 * result + itemCount
        return result
    }
}

/**
 * Sujeto individual detectado en una foto y asignado a un [ClusterEntity].
 */
@Entity(
    tableName = "detected_subjects",
    foreignKeys = [
        ForeignKey(
            entity = MediaEntity::class,
            parentColumns = ["mediaStoreId"],
            childColumns = ["mediaId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = ClusterEntity::class,
            parentColumns = ["clusterId"],
            childColumns = ["clusterId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("mediaId"), Index("clusterId")]
)
data class DetectedSubjectEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val mediaId: Long,
    val clusterId: Long,
    val type: String, // "PERSON" o "PET"
    val embedding: ByteArray
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is DetectedSubjectEntity) return false
        return id == other.id &&
            mediaId == other.mediaId &&
            clusterId == other.clusterId &&
            type == other.type &&
            embedding.contentEquals(other.embedding)
    }

    override fun hashCode(): Int {
        var result = id.hashCode()
        result = 31 * result + mediaId.hashCode()
        result = 31 * result + clusterId.hashCode()
        result = 31 * result + type.hashCode()
        result = 31 * result + embedding.contentHashCode()
        return result
    }
}
