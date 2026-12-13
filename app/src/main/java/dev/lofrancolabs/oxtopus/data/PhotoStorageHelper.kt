package dev.lofrancolabs.oxtopus.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.core.content.FileProvider
import dev.lofrancolabs.oxtopus.domain.CropGeometry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.UUID
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

object PhotoStorageHelper {

    private const val PHOTOS_DIR = "photos"

    suspend fun loadOrientedBitmap(
        context: Context,
        sourceUri: Uri,
        maxDimensionPx: Int = 1440
    ): Bitmap? = withContext(Dispatchers.IO) {
        try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(sourceUri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withContext null

            var sampleSize = 1
            val maxSource = max(bounds.outWidth, bounds.outHeight)
            while (maxSource / sampleSize > maxDimensionPx * 2) {
                sampleSize *= 2
            }

            val orientation = context.contentResolver.openInputStream(sourceUri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            } ?: ExifInterface.ORIENTATION_NORMAL

            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = context.contentResolver.openInputStream(sourceUri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return@withContext null

            val matrix = exifMatrix(orientation)
            val oriented = if (!matrix.isIdentity) {
                Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
            } else {
                decoded
            }
            if (oriented !== decoded) {
                decoded.recycle()
            }

            val maxSide = max(oriented.width, oriented.height)
            if (maxSide > maxDimensionPx) {
                val ratio = maxDimensionPx.toFloat() / maxSide.toFloat()
                val targetW = (oriented.width * ratio).roundToInt().coerceAtLeast(1)
                val targetH = (oriented.height * ratio).roundToInt().coerceAtLeast(1)
                val scaled = Bitmap.createScaledBitmap(oriented, targetW, targetH, true)
                if (scaled !== oriented) {
                    oriented.recycle()
                }
                scaled
            } else {
                oriented
            }
        } catch (_: Exception) {
            null
        }
    }

    fun rotateBitmapQuarterTurns(source: Bitmap, quarterTurns: Int): Bitmap {
        val turns = ((quarterTurns % 4) + 4) % 4
        if (turns == 0) return source
        val matrix = Matrix().apply { postRotate(turns * 90f) }
        return Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
    }

    fun createCroppedBitmap(
        rotatedBitmap: Bitmap,
        viewportPx: Float,
        zoom: Float,
        offsetX: Float,
        offsetY: Float,
        outputSizePx: Int = 640
    ): Bitmap {
        val rect = CropGeometry.computeSourceCropRect(
            bitmapWidth = rotatedBitmap.width,
            bitmapHeight = rotatedBitmap.height,
            viewportPx = viewportPx,
            zoom = zoom,
            offsetX = offsetX,
            offsetY = offsetY
        )
        val cropped = Bitmap.createBitmap(
            rotatedBitmap,
            rect.left,
            rect.top,
            rect.width,
            rect.height
        )
        val targetSize = min(rect.width, outputSizePx).coerceAtLeast(1)
        if (targetSize < rect.width) {
            val scaled = Bitmap.createScaledBitmap(cropped, targetSize, targetSize, true)
            if (scaled !== cropped) {
                cropped.recycle()
            }
            return scaled
        }
        return cropped
    }

    fun createRectangularCroppedBitmap(
        rotatedBitmap: Bitmap,
        leftNorm: Float,
        topNorm: Float,
        rightNorm: Float,
        bottomNorm: Float,
        maxDimensionPx: Int = 1800
    ): Bitmap {
        val rect = CropGeometry.computeNormalizedCropRect(
            bitmapWidth = rotatedBitmap.width,
            bitmapHeight = rotatedBitmap.height,
            leftNorm = leftNorm,
            topNorm = topNorm,
            rightNorm = rightNorm,
            bottomNorm = bottomNorm
        )
        val cropped = Bitmap.createBitmap(
            rotatedBitmap,
            rect.left,
            rect.top,
            rect.width,
            rect.height
        )
        val maxSide = max(cropped.width, cropped.height)
        if (maxSide > maxDimensionPx) {
            val ratio = maxDimensionPx.toFloat() / maxSide.toFloat()
            val targetW = (cropped.width * ratio).roundToInt().coerceAtLeast(1)
            val targetH = (cropped.height * ratio).roundToInt().coerceAtLeast(1)
            val scaled = Bitmap.createScaledBitmap(cropped, targetW, targetH, true)
            if (scaled !== cropped) {
                cropped.recycle()
            }
            return scaled
        }
        return cropped
    }

    fun createAspectCroppedBitmap(
        rotatedBitmap: Bitmap,
        viewportWidthPx: Float,
        viewportHeightPx: Float,
        zoom: Float,
        offsetX: Float,
        offsetY: Float,
        maxOutputWidthPx: Int = 1440
    ): Bitmap {
        val rect = CropGeometry.computeAspectCropRect(
            bitmapWidth = rotatedBitmap.width,
            bitmapHeight = rotatedBitmap.height,
            viewportWidthPx = viewportWidthPx,
            viewportHeightPx = viewportHeightPx,
            zoom = zoom,
            offsetX = offsetX,
            offsetY = offsetY
        )
        val cropped = Bitmap.createBitmap(
            rotatedBitmap,
            rect.left,
            rect.top,
            rect.width,
            rect.height
        )
        if (cropped.width > maxOutputWidthPx) {
            val ratio = maxOutputWidthPx.toFloat() / cropped.width.toFloat()
            val targetW = maxOutputWidthPx
            val targetH = (cropped.height * ratio).roundToInt().coerceAtLeast(1)
            val scaled = Bitmap.createScaledBitmap(cropped, targetW, targetH, true)
            if (scaled !== cropped) {
                cropped.recycle()
            }
            return scaled
        }
        return cropped
    }

    fun createTempCameraUri(context: Context): Uri? {
        return try {
            val dir = File(context.cacheDir, "camera_receipts").apply { mkdirs() }
            val file = File.createTempFile("receipt_cam_", ".jpg", dir)
            FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
        } catch (_: Exception) {
            null
        }
    }

    suspend fun saveBitmapToInternalStorage(
        context: Context,
        bitmap: Bitmap,
        prefix: String
    ): String? = withContext(Dispatchers.IO) {
        try {
            val dir = File(context.filesDir, PHOTOS_DIR).apply { mkdirs() }
            val outFile = File(dir, "${prefix}_${UUID.randomUUID()}.jpg")
            FileOutputStream(outFile).use { out ->
                if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 88, out)) {
                    return@withContext null
                }
            }
            outFile.absolutePath
        } catch (_: Exception) {
            null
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

    suspend fun compressFileToMaxBytes(
        sourcePath: String,
        maxBytes: Int
    ): ByteArray? = withContext(Dispatchers.IO) {
        try {
            val file = File(sourcePath)
            if (!file.exists()) return@withContext null
            val rawBytes = file.readBytes()
            if (rawBytes.size <= maxBytes) return@withContext rawBytes

            val bitmap = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size)
                ?: return@withContext null
            var current = bitmap
            try {
                val qualities = intArrayOf(85, 70, 55, 40)
                for (scaleStep in 0..2) {
                    if (scaleStep > 0) {
                        val nextW = (current.width * 0.72f).roundToInt().coerceAtLeast(160)
                        val nextH = (current.height * 0.72f).roundToInt().coerceAtLeast(160)
                        val scaled = Bitmap.createScaledBitmap(current, nextW, nextH, true)
                        if (current !== bitmap && current !== scaled) {
                            current.recycle()
                        }
                        current = scaled
                    }
                    for (quality in qualities) {
                        val out = ByteArrayOutputStream()
                        if (current.compress(Bitmap.CompressFormat.JPEG, quality, out)) {
                            val bytes = out.toByteArray()
                            if (bytes.size <= maxBytes) {
                                return@withContext bytes
                            }
                        }
                    }
                }
                null
            } finally {
                if (current !== bitmap && !current.isRecycled) {
                    current.recycle()
                }
                if (!bitmap.isRecycled) {
                    bitmap.recycle()
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    fun cachedCloudPhotoFile(context: Context, storagePath: String): File {
        val dir = File(context.filesDir, PHOTOS_DIR).apply { mkdirs() }
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(storagePath.toByteArray(Charsets.UTF_8))
            .take(12)
            .joinToString("") { "%02x".format(it) }
        return File(dir, "cloud_$digest.jpg")
    }

    private fun exifMatrix(orientation: Int): Matrix = Matrix().apply {
        when (orientation) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> setScale(-1f, 1f)
            ExifInterface.ORIENTATION_ROTATE_180 -> setRotate(180f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> {
                setRotate(180f)
                postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                setRotate(90f)
                postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_90 -> setRotate(90f)
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                setRotate(270f)
                postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_270 -> setRotate(270f)
        }
    }
}
