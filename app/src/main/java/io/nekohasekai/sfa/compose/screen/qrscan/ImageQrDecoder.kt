package io.nekohasekai.sfa.compose.screen.qrscan

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.util.Log
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.GlobalHistogramBinarizer
import com.google.zxing.common.HybridBinarizer
import kotlin.math.ceil
import kotlin.math.max

/**
 * Распознавание QR-кода с готовой картинки (галерея, скриншот, фото чужого экрана).
 *
 * Камера декодирует кадры потоком, а сохранённое изображение бывает большим,
 * уменьшенным или слегка размытым. Поэтому пробуем несколько масштабов, оба
 * бинаризатора ZXing и инвертированный вариант.
 */
object ImageQrDecoder {
    private const val TAG = "ImageQrDecoder"

    /** Больше этого размера картинку уменьшаем — ZXing не любит гигантов. */
    private const val MAX_SIDE = 1600
    private const val MID_SIDE = 1000
    private const val MIN_SIDE = 480

    fun decode(context: Context, uri: Uri): String? {
        val original = loadBitmap(context, uri) ?: return null
        val sourceSide = max(original.width, original.height)
        if (sourceSide <= 0) return null

        val targets = listOf(
            minOf(sourceSide, MAX_SIDE),
            minOf(sourceSide, MID_SIDE),
            minOf(sourceSide, MIN_SIDE),
        ).distinct()

        for (target in targets) {
            val bitmap = scaleDown(original, target) ?: continue
            decodeBitmap(bitmap)?.let { text ->
                Log.d(TAG, "Decoded from image, side=$target, length=${text.length}")
                return text
            }
        }
        Log.d(TAG, "No QR code found in image")
        return null
    }

    private fun decodeBitmap(bitmap: Bitmap): String? {
        val width = bitmap.width
        val height = bitmap.height
        if (width <= 0 || height <= 0) return null

        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)

        val source = RGBLuminanceSource(width, height, pixels)
        val inverted = try {
            source.invert()
        } catch (_: Exception) {
            null
        }

        val candidates = buildList {
            add(BinaryBitmap(HybridBinarizer(source)))
            add(BinaryBitmap(GlobalHistogramBinarizer(source)))
            if (inverted != null) {
                add(BinaryBitmap(HybridBinarizer(inverted)))
                add(BinaryBitmap(GlobalHistogramBinarizer(inverted)))
            }
        }

        val hints = mapOf(
            DecodeHintType.TRY_HARDER to true,
            DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
        )

        for (candidate in candidates) {
            try {
                val result = MultiFormatReader().apply { setHints(hints) }.decode(candidate)
                val text = result?.text
                if (!text.isNullOrBlank()) return text
            } catch (_: Exception) {
                // Пробуем следующий вариант: обычная ситуация при переборе.
            }
        }
        return null
    }

    private fun loadBitmap(context: Context, uri: Uri): Bitmap? = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val side = max(info.size.width, info.size.height)
                if (side > MAX_SIDE) {
                    val sample = ceil(side.toFloat() / MAX_SIDE).toInt().coerceAtLeast(1)
                    decoder.setTargetSampleSize(sample)
                }
            }
        } else {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream)
            }
        }
    } catch (e: Exception) {
        Log.w(TAG, "Cannot read image: ${e.javaClass.simpleName}")
        null
    }

    private fun scaleDown(bitmap: Bitmap, targetSide: Int): Bitmap? {
        val width = bitmap.width
        val height = bitmap.height
        val side = max(width, height)
        if (side <= 0 || targetSide <= 0) return null
        if (side <= targetSide) return bitmap

        val ratio = targetSide.toFloat() / side
        val targetWidth = (width * ratio).toInt().coerceAtLeast(1)
        val targetHeight = (height * ratio).toInt().coerceAtLeast(1)
        return try {
            Bitmap.createScaledBitmap(bitmap, targetWidth, targetHeight, true)
        } catch (e: Exception) {
            Log.w(TAG, "Cannot scale image: ${e.javaClass.simpleName}")
            null
        }
    }
}
