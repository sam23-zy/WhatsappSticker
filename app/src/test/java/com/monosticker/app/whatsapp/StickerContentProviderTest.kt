package com.monosticker.app.whatsapp

import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.monosticker.app.MonoStickerApp
import com.monosticker.app.data.PackType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class StickerContentProviderTest {

    private val authority = "com.monosticker.app.stickercontentprovider"
    private lateinit var provider: StickerContentProvider
    private lateinit var app: MonoStickerApp

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        provider = Robolectric.buildContentProvider(StickerContentProvider::class.java).create(authority).get()
    }

    private fun scratch(name: String): File =
        File(app.cacheDir, "${System.nanoTime()}-$name").apply { writeBytes(ByteArray(16)) }

    @Test
    fun metadata_listsAnimatedFlagForAnimatedPack() {
        val pack = app.repository.createPack("Kucing", "Saya", PackType.ANIMATED)

        provider.query(Uri.parse("content://$authority/metadata/${pack.id}"), null, null, null, null)!!.use { c ->
            assertEquals(1, c.count)
            c.moveToFirst()
            assertEquals(pack.id, c.getString(c.getColumnIndexOrThrow(StickerContentProvider.PACK_IDENTIFIER)))
            assertEquals("Kucing", c.getString(c.getColumnIndexOrThrow(StickerContentProvider.PACK_NAME)))
            assertEquals(1, c.getInt(c.getColumnIndexOrThrow(StickerContentProvider.ANIMATED_PACK)))
        }
    }

    @Test
    fun stickers_returnsSoundNameOrNull() {
        val repo = app.repository
        val pack = repo.createPack("Kucing", "Saya", PackType.ANIMATED)
        val loud = repo.addSticker(pack.id, scratch("a.webp"), scratch("a.opus"), scratch("t.png"))
        repo.addSticker(pack.id, scratch("b.webp"), null, null)

        provider.query(Uri.parse("content://$authority/stickers/${pack.id}"), null, null, null, null)!!.use { c ->
            assertEquals(2, c.count)
            val soundCol = c.getColumnIndexOrThrow(StickerContentProvider.STICKER_SOUND_FILE_NAME)
            c.moveToFirst()
            assertEquals(loud.soundFileName, c.getString(soundCol))
            c.moveToNext()
            assertNull(c.getString(soundCol))
        }
    }

    @Test
    fun stickersAsset_opensTheStoredFile() {
        val repo = app.repository
        val pack = repo.createPack("Kucing", "Saya", PackType.ANIMATED)
        val s = repo.addSticker(pack.id, scratch("a.webp"), scratch("a.opus"), scratch("t.png"))

        val fd = provider.openAssetFile(
            Uri.parse("content://$authority/stickers_asset/${pack.id}/${s.soundFileName}"), "r",
        )

        assertNotNull(fd)
        fd!!.close()
    }

    @Test
    fun accessibilityText_staysWithinWhatsAppLimit_forLongPackNames() {
        val repo = app.repository
        val pack = repo.createPack("x".repeat(128), "Saya", PackType.STATIC)
        repo.addSticker(pack.id, scratch("a.webp"), null, scratch("t.png"))

        provider.query(Uri.parse("content://$authority/stickers/${pack.id}"), null, null, null, null)!!.use { c ->
            c.moveToFirst()
            val text = c.getString(c.getColumnIndexOrThrow(StickerContentProvider.STICKER_ACCESSIBILITY_TEXT))
            org.junit.Assert.assertTrue(text.length <= 125)
        }
    }
}
