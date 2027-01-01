package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import com.example.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

object ImageUtils {
    const val PRESET_SPRINT = "sprint"
    const val PRESET_HURDLES = "hurdles"
    const val PRESET_RELAY = "relay"
    const val PRESET_STADIUM = "stadium"
    const val PRESET_CUSTOM = "custom"
    const val PRESET_TEXT_ONLY = "text_only"

    private val legacyPresetKeys = setOf(PRESET_SPRINT, PRESET_HURDLES, PRESET_RELAY, PRESET_STADIUM)

    /**
     * Returns true for legacy posts/stories that relied solely on built-in track preset images
     * with no user-provided photo.
     */
    fun isLegacyTrackPresetMedia(mediaPreset: String?, photoBase64: String?): Boolean {
        if (!photoBase64.isNullOrBlank()) return false
        val key = mediaPreset?.trim()?.lowercase().orEmpty()
        return key in legacyPresetKeys
    }

    /** Returns true if a reel thumbnail/video URL points to a built-in legacy track preset resource. */
    fun isLegacyTrackPresetReel(videoUrl: String?, thumbnailUrl: String?): Boolean {
        val v = videoUrl?.trim().orEmpty()
        if (v.isBlank()) return true
        val t = thumbnailUrl?.trim()?.lowercase().orEmpty()
        return v.startsWith("android.resource://") &&
            (v.contains("img_track_") || v.contains("img_team_relay") || v.contains("img_stadium_hero")) ||
            (t.contains("img_track_") || t.contains("img_team_relay") || t.contains("img_stadium_hero"))
    }

    val trackPresets: List<String> = emptyList()

    fun drawableForPreset(preset: String): Int = when (preset) {
        PRESET_HURDLES -> R.drawable.img_track_hurdles_1798292692833
        PRESET_RELAY -> R.drawable.img_team_relay_1798292692563
        PRESET_STADIUM -> R.drawable.img_stadium_hero_1798292691634
        else -> R.drawable.img_track_sprint_1798292692833
    }

    fun decodeBase64Bytes(base64: String?): ByteArray? {
        if (base64.isNullOrBlank()) return null
        return try {
            Base64.decode(base64, Base64.DEFAULT)
        } catch (_: Exception) {
            null
        }
    }

    suspend fun compressUriToBase64(
        context: Context,
        uri: Uri,
        maxDimension: Int = 720,
        maxBase64Length: Int = 400_000
    ): String? = withContext(Dispatchers.IO) {
        try {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOpts)
            }
            val origW = boundsOpts.outWidth
            val origH = boundsOpts.outHeight
            if (origW <= 0 || origH <= 0) return@withContext null

            var sampleSize = 1
            while (origW / sampleSize > maxDimension * 2 || origH / sampleSize > maxDimension * 2) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return@withContext null

            val scale = minOf(
                1f,
                maxDimension.toFloat() / maxOf(decoded.width, decoded.height).toFloat()
            )
            val scaled = if (scale < 1f) {
                Bitmap.createScaledBitmap(
                    decoded,
                    (decoded.width * scale).toInt().coerceAtLeast(1),
                    (decoded.height * scale).toInt().coerceAtLeast(1),
                    true
                )
            } else {
                decoded
            }

            val output = ByteArrayOutputStream()
            var quality = 72
            var encoded: String
            do {
                output.reset()
                scaled.compress(Bitmap.CompressFormat.JPEG, quality, output)
                encoded = Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP)
                quality -= 12
            } while (encoded.length > maxBase64Length && quality >= 24)

            if (scaled != decoded) scaled.recycle()
            decoded.recycle()

            if (encoded.length <= maxBase64Length) encoded else null
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Produces a crisp, EXIF-oriented, center-cropped square HD avatar JPEG encoded as Base64
     * within Firestore's 420,000 char avatarBase64 limit.
     */
    suspend fun compressAvatarToBase64(
        context: Context,
        uri: Uri,
        targetSizePx: Int = 512,
        maxBase64Length: Int = 390_000
    ): String? = withContext(Dispatchers.IO) {
        try {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOpts)
            }
            val origW = boundsOpts.outWidth
            val origH = boundsOpts.outHeight
            if (origW <= 0 || origH <= 0) return@withContext null

            var sampleSize = 1
            while (origW / sampleSize > targetSizePx * 2 && origH / sampleSize > targetSizePx * 2) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val rawBitmap = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return@withContext null

            val rotationDegrees = try {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    val exif = android.media.ExifInterface(stream)
                    when (
                        exif.getAttributeInt(
                            android.media.ExifInterface.TAG_ORIENTATION,
                            android.media.ExifInterface.ORIENTATION_NORMAL
                        )
                    ) {
                        android.media.ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                        android.media.ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                        android.media.ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                        else -> 0f
                    }
                } ?: 0f
            } catch (_: Exception) {
                0f
            }

            val oriented = if (rotationDegrees != 0f) {
                val matrix = android.graphics.Matrix().apply { postRotate(rotationDegrees) }
                Bitmap.createBitmap(rawBitmap, 0, 0, rawBitmap.width, rawBitmap.height, matrix, true)
                    .also { if (it != rawBitmap) rawBitmap.recycle() }
            } else {
                rawBitmap
            }

            // Center-crop to a crisp square before scaling
            val squareEdge = minOf(oriented.width, oriented.height)
            val cropX = (oriented.width - squareEdge) / 2
            val cropY = (oriented.height - squareEdge) / 2
            val cropped = if (oriented.width != oriented.height) {
                Bitmap.createBitmap(oriented, cropX, cropY, squareEdge, squareEdge)
                    .also { if (it != oriented) oriented.recycle() }
            } else {
                oriented
            }

            val finalBitmap = if (cropped.width != targetSizePx) {
                Bitmap.createScaledBitmap(cropped, targetSizePx, targetSizePx, true)
                    .also { if (it != cropped) cropped.recycle() }
            } else {
                cropped
            }

            val output = ByteArrayOutputStream()
            var quality = 94
            var encoded: String
            do {
                output.reset()
                finalBitmap.compress(Bitmap.CompressFormat.JPEG, quality, output)
                encoded = Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP)
                quality -= 6
            } while (encoded.length > maxBase64Length && quality >= 40)

            finalBitmap.recycle()
            if (encoded.length <= maxBase64Length) encoded else null
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Creates a secure temporary content URI backed by FileProvider for full-res camera capture.
     */
    fun createCameraTempUri(context: Context, prefix: String): Uri {
        val dir = java.io.File(context.cacheDir, "captures").apply { mkdirs() }
        val file = java.io.File.createTempFile("${prefix}_", ".jpg", dir)
        return androidx.core.content.FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
    }

    /**
     * Produces a crisp, EXIF-oriented JPEG suitable for national ID card readability
     * while staying comfortably within Firestore's document size limit.
     */
    suspend fun compressDocumentToBase64(
        context: Context,
        uri: Uri,
        maxDimension: Int = 1280,
        maxBase64Length: Int = 600_000
    ): String? = withContext(Dispatchers.IO) {
        try {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOpts)
            }
            val origW = boundsOpts.outWidth
            val origH = boundsOpts.outHeight
            if (origW <= 0 || origH <= 0) return@withContext null

            var sampleSize = 1
            while (origW / sampleSize > maxDimension * 2 || origH / sampleSize > maxDimension * 2) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val rawBitmap = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return@withContext null

            val rotationDegrees = try {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    val exif = android.media.ExifInterface(stream)
                    when (
                        exif.getAttributeInt(
                            android.media.ExifInterface.TAG_ORIENTATION,
                            android.media.ExifInterface.ORIENTATION_NORMAL
                        )
                    ) {
                        android.media.ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                        android.media.ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                        android.media.ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                        else -> 0f
                    }
                } ?: 0f
            } catch (_: Exception) {
                0f
            }

            val oriented = if (rotationDegrees != 0f) {
                val matrix = android.graphics.Matrix().apply { postRotate(rotationDegrees) }
                Bitmap.createBitmap(rawBitmap, 0, 0, rawBitmap.width, rawBitmap.height, matrix, true)
                    .also { if (it != rawBitmap) rawBitmap.recycle() }
            } else {
                rawBitmap
            }

            val scale = minOf(
                1f,
                maxDimension.toFloat() / maxOf(oriented.width, oriented.height).toFloat()
            )
            val finalBitmap = if (scale < 1f) {
                Bitmap.createScaledBitmap(
                    oriented,
                    (oriented.width * scale).toInt().coerceAtLeast(1),
                    (oriented.height * scale).toInt().coerceAtLeast(1),
                    true
                ).also { if (it != oriented) oriented.recycle() }
            } else {
                oriented
            }

            val output = ByteArrayOutputStream()
            // Try crisp 85% -> 82% -> 80% JPEG quality first so ID text remains razor sharp.
            val qualitySteps = intArrayOf(85, 82, 80, 72, 64, 56)
            var encoded = ""
            for (q in qualitySteps) {
                output.reset()
                finalBitmap.compress(Bitmap.CompressFormat.JPEG, q, output)
                encoded = Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP)
                if (encoded.length <= maxBase64Length) break
            }

            finalBitmap.recycle()
            if (encoded.length <= maxBase64Length) encoded else null
        } catch (_: Exception) {
            null
        }
    }
}


