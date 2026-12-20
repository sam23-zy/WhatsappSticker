package com.monosticker.app.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.random.Random

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ImageStickerMakerTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    private fun photo(w: Int, h: Int, noisy: Boolean = false): Uri {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val rnd = Random(1)
        for (x in 0 until w step 4) for (y in 0 until h step 4) {
            bmp.setPixel(x, y, if (noisy) rnd.nextInt() or Color.BLACK else Color.rgb(x % 256, y % 256, 120))
        }
        val f = File(context.cacheDir, "p${System.nanoTime()}.png")
        f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return Uri.fromFile(f)
    }

    @Test
    fun widePhoto_becomes512SquareUnder100KB_withTray96() = runBlocking {
        val made = ImageStickerMaker(context).make(photo(1200, 600), FitMode.CROP).getOrThrow()

        val s = BitmapFactory.decodeFile(made.sticker.path)
        assertEquals(512, s.width)
        assertEquals(512, s.height)
        assertTrue(made.sticker.length() <= 100 * 1024)
        assertEquals(null, made.sound)
        val t = BitmapFactory.decodeFile(made.tray.path)
        assertEquals(96, t.width)
        assertTrue(made.tray.length() <= 50 * 1024)
    }

    @Test
    fun fitMode_keepsTransparentCorners() = runBlocking {
        val made = ImageStickerMaker(context).make(photo(1200, 600), FitMode.FIT).getOrThrow()

        val s = BitmapFactory.decodeFile(made.sticker.path)
        assertEquals(0, Color.alpha(s.getPixel(5, 5)))
    }

    @Test
    fun noisyPhoto_isStillSqueezedUnder100KB() = runBlocking {
        val made = ImageStickerMaker(context).make(photo(1024, 1024, noisy = true), FitMode.CROP).getOrThrow()

        assertTrue(made.sticker.length() <= 100 * 1024)
    }
}
