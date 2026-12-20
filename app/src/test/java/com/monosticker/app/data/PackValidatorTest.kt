package com.monosticker.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PackValidatorTest {

    private fun pack(
        count: Int,
        type: PackType = PackType.STATIC,
        tray: String? = "tray.png",
        sound: String? = null,
    ) = StickerPack(
        id = "p1",
        name = "Kucing",
        publisher = "Saya",
        type = type,
        trayFileName = tray,
        stickers = (1..count).map { Sticker(id = "s$it", fileName = "s$it.webp", soundFileName = sound) },
    )

    private val small: (String) -> Long = { 10_000L }

    @Test
    fun fewerThanThreeStickers_isTooFew() {
        assertEquals(listOf(PackIssue.TooFew(3)), PackValidator.validate(pack(2), small))
    }

    @Test
    fun moreThanThirtyStickers_isTooMany() {
        assertEquals(listOf(PackIssue.TooMany(30)), PackValidator.validate(pack(31), small))
    }

    @Test
    fun missingTray_isReported() {
        assertEquals(listOf(PackIssue.MissingTray), PackValidator.validate(pack(3, tray = null), small))
    }

    @Test
    fun staticStickerOver100KB_isTooLarge() {
        val sizes: (String) -> Long = { if (it == "s2.webp") 101 * 1024L else 10_000L }
        assertEquals(
            listOf(PackIssue.FileTooLarge("s2.webp", 100 * 1024L)),
            PackValidator.validate(pack(3), sizes),
        )
    }

    @Test
    fun animatedStickerAt499KB_isAccepted() {
        val sizes: (String) -> Long = { if (it.endsWith(".webp")) 499 * 1024L else 10_000L }
        assertTrue(PackValidator.validate(pack(3, PackType.ANIMATED), sizes).isEmpty())
    }

    @Test
    fun trayOver50KB_isTooLarge() {
        val sizes: (String) -> Long = { if (it == "tray.png") 51 * 1024L else 10_000L }
        assertEquals(
            listOf(PackIssue.FileTooLarge("tray.png", 50 * 1024L)),
            PackValidator.validate(pack(3), sizes),
        )
    }

    @Test
    fun soundOver256KB_isInvalid() {
        val sizes: (String) -> Long = { if (it.endsWith(".opus")) 257 * 1024L else 10_000L }
        val issues = PackValidator.validate(pack(3, PackType.ANIMATED, sound = "a.opus"), sizes)
        assertTrue(issues.isNotEmpty())
        assertTrue(issues.all { it == PackIssue.SoundInvalid("a.opus") })
    }

    @Test
    fun soundWithPathTraversalName_isInvalid() {
        val issues = PackValidator.validate(pack(3, PackType.ANIMATED, sound = "../x.opus"), small)
        assertTrue(issues.contains(PackIssue.SoundInvalid("../x.opus")))
    }

    @Test
    fun soundWithWrongExtension_isInvalid() {
        val issues = PackValidator.validate(pack(3, PackType.ANIMATED, sound = "x.mp3"), small)
        assertTrue(issues.contains(PackIssue.SoundInvalid("x.mp3")))
    }

    @Test
    fun validPack_hasNoIssues() {
        assertTrue(PackValidator.validate(pack(3, PackType.ANIMATED, sound = "a.opus"), small).isEmpty())
    }
}
