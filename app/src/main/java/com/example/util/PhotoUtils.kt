package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

object PhotoUtils {
    private const val MAX_DIM = 800
    private const val JPEG_QUALITY = 80

    /**
     * Compresses a picked image Uri to max ~800px JPEG inside app-private storage (`filesDir/product_photos/`).
     * Requires zero runtime storage permissions when paired with Android Photo Picker.
     */
    suspend fun saveCompressedProductPhoto(context: Context, uri: Uri): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val resolver = context.contentResolver

                // First pass: decode bounds only
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }

                var sampleSize = 1
                val largest = maxOf(bounds.outWidth, bounds.outHeight)
                while (largest / sampleSize > MAX_DIM * 2) {
                    sampleSize *= 2
                }

                // Second pass: decode subsampled bitmap
                val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                val decoded = resolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, decodeOpts)
                } ?: throw IllegalStateException("ছবিটি পড়া যায়নি")

                val scaled = scaleDownIfNeeded(decoded, MAX_DIM)
                val dir = File(context.filesDir, "product_photos").apply { mkdirs() }
                val outFile = File(dir, "prod_${UUID.randomUUID().toString().take(8)}.jpg")
                FileOutputStream(outFile).use { fos ->
                    scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, fos)
                }
                if (scaled !== decoded) decoded.recycle()
                scaled.recycle()
                outFile.absolutePath
            }
        }

    fun loadThumbnail(path: String, maxPx: Int = 240): Bitmap? {
        if (path.isBlank()) return null
        val file = File(path)
        if (!file.exists()) return null
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            var sample = 1
            val maxSide = maxOf(bounds.outWidth, bounds.outHeight)
            while (maxSide / sample > maxPx * 2) sample *= 2
            BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
        }.getOrNull()
    }

    fun generateInternalCode(): String {
        val stamp = java.text.SimpleDateFormat("yyMMdd", java.util.Locale.US).format(java.util.Date())
        val rand = (1000..9999).random()
        return "INT-$stamp-$rand"
    }

    private fun scaleDownIfNeeded(src: Bitmap, maxDim: Int): Bitmap {
        val w = src.width
        val h = src.height
        val longest = maxOf(w, h)
        if (longest <= maxDim) return src
        val ratio = maxDim.toFloat() / longest.toFloat()
        return Bitmap.createScaledBitmap(
            src,
            (w * ratio).toInt().coerceAtLeast(1),
            (h * ratio).toInt().coerceAtLeast(1),
            true
        )
    }
}
