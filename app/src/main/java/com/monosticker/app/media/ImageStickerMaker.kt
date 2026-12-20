package com.monosticker.app.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.net.Uri
import android.os.Build
import com.monosticker.app.data.PackValidator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import kotlin.math.max
import kotlin.math.min

/** Turns a picked photo into a 512×512 static WebP (≤100 KB) and a 96×96 PNG tray icon. */
class ImageStickerMaker(private val context: Context) {

    suspend fun make(uri: Uri, mode: FitMode): Result<MadeSticker> = withContext(Dispatchers.IO) {
        runCatching {
            val source = decode(uri) ?: throw StickerMakeException("Couldn't open this photo.")
            val work = File(context.cacheDir, "work/${UUID.randomUUID()}").apply { mkdirs() }

            val square = render(source, 512, mode)
            val sticker = File(work, "sticker.webp")
            var quality = 90
            while (true) {
                sticker.outputStream().use { square.compress(webpFormat(), quality, it) }
                if (sticker.length() <= PackValidator.MAX_STATIC) break
                if (quality <= 20) throw StickerMakeException("This photo is too detailed to fit in 100 KB.")
                quality -= 10
            }

            val tray = File(work, "tray.png")
            tray.outputStream().use { render(source, 96, mode).compress(Bitmap.CompressFormat.PNG, 100, it) }
            MadeSticker(sticker, null, tray)
        }
    }

    private fun decode(uri: Uri): Bitmap? =
        if (Build.VERSION.SDK_INT >= 28) {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val longest = max(info.size.width, info.size.height)
                if (longest > 2048) decoder.setTargetSampleSize(longest / 1024)
            }
        } else {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            val opts = BitmapFactory.Options().apply {
                inSampleSize = max(1, max(bounds.outWidth, bounds.outHeight) / 1024)
            }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
        }

    private fun render(src: Bitmap, size: Int, mode: FitMode): Bitmap {
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
        val w = src.width.toFloat()
        val h = src.height.toFloat()
        when (mode) {
            FitMode.CROP -> {
                val side = min(w, h)
                val left = ((w - side) / 2).toInt()
                val top = ((h - side) / 2).toInt()
                canvas.drawBitmap(src, Rect(left, top, left + side.toInt(), top + side.toInt()), RectF(0f, 0f, size.toFloat(), size.toFloat()), paint)
            }
            FitMode.FIT -> {
                val scale = size / max(w, h)
                val dw = w * scale
                val dh = h * scale
                val dst = RectF((size - dw) / 2, (size - dh) / 2, (size + dw) / 2, (size + dh) / 2)
                canvas.drawBitmap(src, null, dst, paint)
            }
        }
        return out
    }

    @Suppress("DEPRECATION")
    private fun webpFormat(): Bitmap.CompressFormat =
        if (Build.VERSION.SDK_INT >= 30) Bitmap.CompressFormat.WEBP_LOSSY else Bitmap.CompressFormat.WEBP
}
