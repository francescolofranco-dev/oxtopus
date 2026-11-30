package dev.lofrancolabs.oxtopus.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.min

object PhotoStorageHelper {

    private const val PHOTOS_DIR = "photos"

    suspend fun copyAndResizeSquareImage(
        context: Context,
        sourceUri: Uri,
        prefix: String,
        maxSizePx: Int = 256
    ): String? = withContext(Dispatchers.IO) {
        val decoded = context.contentResolver.openInputStream(sourceUri)?.use { stream ->
            BitmapFactory.decodeStream(stream)
        } ?: return@withContext null

        var cropped: Bitmap? = null
        var scaled: Bitmap? = null
        try {
            val size = min(decoded.width, decoded.height)
            if (size <= 0) return@withContext null
            val x = (decoded.width - size) / 2
            val y = (decoded.height - size) / 2
            cropped = Bitmap.createBitmap(decoded, x, y, size, size)
            val targetSize = min(size, maxSizePx)
            scaled = if (targetSize < size) {
                Bitmap.createScaledBitmap(cropped, targetSize, targetSize, true)
            } else {
                cropped
            }

            val dir = File(context.filesDir, PHOTOS_DIR).apply { mkdirs() }
            val outFile = File(dir, "${prefix}_${UUID.randomUUID()}.jpg")
            FileOutputStream(outFile).use { out ->
                if (!scaled.compress(Bitmap.CompressFormat.JPEG, 85, out)) {
                    return@withContext null
                }
            }
            outFile.absolutePath
        } catch (_: Exception) {
            null
        } finally {
            if (scaled != null && scaled !== cropped && scaled !== decoded) {
                scaled.recycle()
            }
            if (cropped != null && cropped !== decoded) {
                cropped.recycle()
            }
            decoded.recycle()
        }
    }

    fun deletePhotoIfInternal(context: Context, path: String?) {
        if (path.isNullOrBlank()) return
        try {
            val photosRoot = File(context.filesDir, PHOTOS_DIR).canonicalFile
            val target = File(path).canonicalFile
            if (target.path.startsWith(photosRoot.path + File.separator) && target.exists()) {
                target.delete()
            }
        } catch (_: Exception) {
            // Ignore cleanup errors for local photo cache files
        }
    }
}
