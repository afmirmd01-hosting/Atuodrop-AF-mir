package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.util.Base64
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

private const val MAX_DIMENSION_PX = 720
private const val MAX_BASE64_LENGTH = 240_000

suspend fun encodeScreenshotToBase64(context: Context, uri: Uri): Result<String> =
    withContext(Dispatchers.IO) {
        runCatching {
            val rawBitmap = loadScaledBitmap(context, uri)
                ?: throw IllegalArgumentException("Screenshot image read nahi ho saki")

            val scaledBitmap = scaleDownIfNeeded(rawBitmap, MAX_DIMENSION_PX)
            if (scaledBitmap !== rawBitmap) {
                rawBitmap.recycle()
            }

            var quality = 74
            var encoded = ""
            while (quality >= 25) {
                val out = ByteArrayOutputStream()
                scaledBitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
                val candidate = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
                if (candidate.length <= MAX_BASE64_LENGTH || quality == 25) {
                    encoded = candidate
                    break
                }
                quality -= 12
            }
            scaledBitmap.recycle()

            if (encoded.length < 50 || encoded.length > 275_000) {
                throw IllegalArgumentException("Screenshot size zyada bada hai, choti image select karein")
            }
            encoded
        }
    }

private fun loadScaledBitmap(context: Context, uri: Uri): Bitmap? {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        val source = ImageDecoder.createSource(context.contentResolver, uri)
        return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            val maxSide = max(info.size.width, info.size.height)
            if (maxSide > MAX_DIMENSION_PX) {
                val ratio = MAX_DIMENSION_PX.toFloat() / maxSide.toFloat()
                decoder.setTargetSize(
                    (info.size.width * ratio).roundToInt().coerceAtLeast(1),
                    (info.size.height * ratio).roundToInt().coerceAtLeast(1)
                )
            }
            decoder.isMutableRequired = false
        }
    }

    val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use { input ->
        BitmapFactory.decodeStream(input, null, boundsOpts)
    }
    var sampleSize = 1
    val maxSide = max(boundsOpts.outWidth, boundsOpts.outHeight)
    while (maxSide / sampleSize > MAX_DIMENSION_PX * 2) {
        sampleSize *= 2
    }
    val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
    return context.contentResolver.openInputStream(uri)?.use { input ->
        BitmapFactory.decodeStream(input, null, decodeOpts)
    }
}

private fun scaleDownIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
    val largest = max(bitmap.width, bitmap.height)
    if (largest <= maxDim || largest <= 0) return bitmap
    val scale = maxDim.toFloat() / largest.toFloat()
    val targetW = (bitmap.width * scale).roundToInt().coerceAtLeast(1)
    val targetH = (bitmap.height * scale).roundToInt().coerceAtLeast(1)
    return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
}

fun decodeBase64ToImageBitmap(base64: String): ImageBitmap? {
    val clean = base64.trim()
    if (clean.isEmpty()) return null
    return runCatching {
        val bytes = Base64.decode(clean, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
    }.getOrNull()
}
