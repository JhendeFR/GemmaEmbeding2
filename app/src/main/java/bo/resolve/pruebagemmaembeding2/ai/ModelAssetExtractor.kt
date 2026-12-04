package bo.resolve.pruebagemmaembeding2.ai

import android.content.Context
import java.io.File
import java.io.FileOutputStream

/**
 * Copia modelos grandes desde assets al almacenamiento privado de la app una sola vez,
 * usando un archivo temporal para garantizar integridad ante cancelaciones.
 */
object ModelAssetExtractor {

    fun ensureAssetExtracted(context: Context, assetName: String, relativeDestDir: String = "models"): File {
        val targetDir = File(context.filesDir, relativeDestDir).apply { mkdirs() }
        val targetFile = File(targetDir, assetName)

        val expectedSize = runCatching {
            context.assets.openFd(assetName).use { it.length }
        }.getOrDefault(-1L)

        if (targetFile.exists() && targetFile.length() > 0L &&
            (expectedSize <= 0L || targetFile.length() == expectedSize)
        ) {
            return targetFile
        }

        val tempFile = File(targetDir, "$assetName.tmp")
        if (tempFile.exists()) tempFile.delete()

        context.assets.open(assetName).use { input ->
            FileOutputStream(tempFile).use { output ->
                val buffer = ByteArray(1024 * 1024)
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    output.write(buffer, 0, read)
                }
                output.fd.sync()
            }
        }

        if (targetFile.exists()) targetFile.delete()
        check(tempFile.renameTo(targetFile)) {
            "No se pudo mover el modelo extraído a ${targetFile.absolutePath}"
        }
        return targetFile
    }
}
