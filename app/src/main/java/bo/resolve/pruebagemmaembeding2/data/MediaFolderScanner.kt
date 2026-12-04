package bo.resolve.pruebagemmaembeding2.data

import android.content.ContentUris
import android.content.Context
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class MediaFolder(
    val bucketId: Long,
    val name: String,
    val imageCount: Int,
    val coverUri: String
)

/**
 * Descubre las carpetas (buckets) de MediaStore con su conteo de imágenes y portada.
 */
object MediaFolderScanner {

    suspend fun loadFolders(context: Context): List<MediaFolder> = withContext(Dispatchers.IO) {
        val grouped = linkedMapOf<Long, MutableFolderAccumulator>()
        val projection = arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.BUCKET_ID,
            MediaStore.Images.Media.BUCKET_DISPLAY_NAME
        )

        context.contentResolver.query(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            projection,
            null,
            null,
            "${MediaStore.Images.Media.DATE_ADDED} DESC"
        )?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
            val bucketIdCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.BUCKET_ID)
            val bucketNameCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.BUCKET_DISPLAY_NAME)

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idCol)
                val bucketId = cursor.getLong(bucketIdCol)
                val bucketName = cursor.getString(bucketNameCol)?.takeIf { it.isNotBlank() }
                    ?: "Sin carpeta"

                val existing = grouped[bucketId]
                if (existing == null) {
                    val coverUri = ContentUris.withAppendedId(
                        MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                        id
                    ).toString()
                    grouped[bucketId] = MutableFolderAccumulator(
                        bucketId = bucketId,
                        name = bucketName,
                        count = 1,
                        coverUri = coverUri
                    )
                } else {
                    existing.count++
                }
            }
        }

        grouped.values
            .map { MediaFolder(it.bucketId, it.name, it.count, it.coverUri) }
            .sortedByDescending { it.imageCount }
    }

    private class MutableFolderAccumulator(
        val bucketId: Long,
        val name: String,
        var count: Int,
        val coverUri: String
    )
}
