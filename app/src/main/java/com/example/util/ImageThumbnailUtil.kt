package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.min

private const val TARGET_SIZE_PX = 280
private const val MAX_BASE64_LENGTH = 140_000

private val thumbnailCache = LruCache<String, ImageBitmap>(100)

suspend fun compressUriToBase64Thumbnail(context: Context, uri: Uri): String? =
    withContext(Dispatchers.IO) {
        try {
            val resolver = context.contentResolver

            // 1. Read EXIF orientation safely (API 24+ supports InputStream)
            val rotationDegrees = resolver.openInputStream(uri)?.use { stream ->
                val exif = ExifInterface(stream)
                when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            } ?: 0f

            // 2. Decode image bounds first to avoid OOM on high-res camera photos
            val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOptions)
            }
            if (boundsOptions.outWidth <= 0 || boundsOptions.outHeight <= 0) return@withContext null

            var sampleSize = 1
            val minSide = min(boundsOptions.outWidth, boundsOptions.outHeight)
            while (minSide / (sampleSize * 2) >= TARGET_SIZE_PX) {
                sampleSize *= 2
            }

            val decodeOptions = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOptions)
            } ?: return@withContext null

            // 3. Apply EXIF rotation if needed
            val oriented = if (rotationDegrees != 0f) {
                val matrix = Matrix().apply { postRotate(rotationDegrees) }
                Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true).also {
                    if (it !== decoded) decoded.recycle()
                }
            } else {
                decoded
            }

            // 4. Center-crop to a clean 1:1 square
            val cropSide = min(oriented.width, oriented.height)
            val cropX = (oriented.width - cropSide) / 2
            val cropY = (oriented.height - cropSide) / 2
            val squared = Bitmap.createBitmap(oriented, cropX, cropY, cropSide, cropSide)
            if (squared !== oriented) oriented.recycle()

            // 5. Scale smoothly to TARGET_SIZE_PX x TARGET_SIZE_PX
            val scaled = if (squared.width != TARGET_SIZE_PX) {
                Bitmap.createScaledBitmap(squared, TARGET_SIZE_PX, TARGET_SIZE_PX, true).also {
                    if (it !== squared) squared.recycle()
                }
            } else {
                squared
            }

            // 6. Compress as JPEG while staying strictly under Firestore rule size cap
            val qualities = listOf(80, 68, 55, 42)
            var resultBase64: String? = null
            for (quality in qualities) {
                val out = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
                val encoded = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
                if (encoded.length <= MAX_BASE64_LENGTH) {
                    resultBase64 = encoded
                    break
                }
            }
            scaled.recycle()
            resultBase64
        } catch (_: Exception) {
            null
        }
    }

fun decodeThumbnailBitmap(base64: String): ImageBitmap? {
    if (base64.isBlank()) return null
    val cacheKey = "${base64.length}_${base64.hashCode()}"
    thumbnailCache.get(cacheKey)?.let { return it }

    return try {
        val bytes = Base64.decode(base64, Base64.DEFAULT)
        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
        val imageBitmap = bitmap.asImageBitmap()
        thumbnailCache.put(cacheKey, imageBitmap)
        imageBitmap
    } catch (_: Exception) {
        null
    }
}
