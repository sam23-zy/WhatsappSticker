package com.monosticker.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class StickerRepositoryTest {

    @get:Rule val tmp = TemporaryFolder()

    private fun scratch(name: String, bytes: Int = 10): File =
        File(tmp.newFolder(), name).apply { writeBytes(ByteArray(bytes)) }

    @Test
    fun createdPack_survivesNewRepositoryInstance() {
        val root = tmp.newFolder("root")
        val created = StickerRepository(root).createPack("Kucing", "Saya", PackType.ANIMATED)

        val reloaded = StickerRepository(root).pack(created.id)

        assertEquals(created, reloaded)
    }

    @Test
    fun addSticker_movesFilesIntoPackFolder_andSetsTrayFromFirstSticker() {
        val repo = StickerRepository(tmp.newFolder("root"))
        val pack = repo.createPack("Kucing", "Saya", PackType.ANIMATED)

        val sticker = repo.addSticker(pack.id, scratch("a.webp"), scratch("a.opus"), scratch("t.png"))

        val updated = repo.pack(pack.id)!!
        assertTrue(repo.file(pack.id, sticker.fileName).exists())
        assertTrue(repo.file(pack.id, sticker.soundFileName!!).exists())
        assertTrue(sticker.soundFileName!!.endsWith(".opus"))
        assertNotNull(updated.trayFileName)
        assertTrue(repo.file(pack.id, updated.trayFileName!!).exists())
    }

    @Test
    fun addSticker_withoutSound_hasNullSoundName() {
        val repo = StickerRepository(tmp.newFolder("root"))
        val pack = repo.createPack("Diam", "Saya", PackType.STATIC)

        val sticker = repo.addSticker(pack.id, scratch("a.webp"), null, scratch("t.png"))

        assertNull(sticker.soundFileName)
    }

    @Test
    fun secondSticker_keepsExistingTray() {
        val repo = StickerRepository(tmp.newFolder("root"))
        val pack = repo.createPack("Kucing", "Saya", PackType.STATIC)
        repo.addSticker(pack.id, scratch("a.webp"), null, scratch("t1.png"))
        val trayAfterFirst = repo.pack(pack.id)!!.trayFileName

        repo.addSticker(pack.id, scratch("b.webp"), null, scratch("t2.png"))

        assertEquals(trayAfterFirst, repo.pack(pack.id)!!.trayFileName)
    }

    @Test
    fun addAndRemove_bumpImageDataVersion() {
        val repo = StickerRepository(tmp.newFolder("root"))
        val pack = repo.createPack("Kucing", "Saya", PackType.STATIC)
        val v0 = pack.imageDataVersion

        val s = repo.addSticker(pack.id, scratch("a.webp"), null, scratch("t.png"))
        val v1 = repo.pack(pack.id)!!.imageDataVersion
        repo.removeSticker(pack.id, s.id)
        val v2 = repo.pack(pack.id)!!.imageDataVersion

        assertTrue(v1 > v0)
        assertTrue(v2 > v1)
    }

    @Test
    fun removeSticker_deletesItsFiles() {
        val repo = StickerRepository(tmp.newFolder("root"))
        val pack = repo.createPack("Kucing", "Saya", PackType.ANIMATED)
        val s = repo.addSticker(pack.id, scratch("a.webp"), scratch("a.opus"), scratch("t.png"))

        repo.removeSticker(pack.id, s.id)

        assertFalse(repo.file(pack.id, s.fileName).exists())
        assertFalse(repo.file(pack.id, s.soundFileName!!).exists())
        assertTrue(repo.pack(pack.id)!!.stickers.isEmpty())
    }

    @Test
    fun deletePack_removesItFromListAndDisk() {
        val root = tmp.newFolder("root")
        val repo = StickerRepository(root)
        val pack = repo.createPack("Kucing", "Saya", PackType.STATIC)
        repo.addSticker(pack.id, scratch("a.webp"), null, scratch("t.png"))

        repo.deletePack(pack.id)

        assertNull(repo.pack(pack.id))
        assertTrue(repo.packs.value.isEmpty())
        assertFalse(File(root, "packs/${pack.id}").exists())
    }

    @Test
    fun corruptJson_startsEmptyInsteadOfCrashing() {
        val root = tmp.newFolder("root")
        File(root, "packs.json").writeText("{not json")

        assertTrue(StickerRepository(root).packs.value.isEmpty())
    }
}
