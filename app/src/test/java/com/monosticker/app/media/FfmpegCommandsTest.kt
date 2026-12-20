package com.monosticker.app.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FfmpegCommandsTest {

    @Test
    fun clampTrim_limitsRangeToTenSeconds() {
        assertEquals(0L to 10_000L, FfmpegCommands.clampTrim(0, 15_000, 20_000))
    }

    @Test
    fun clampTrim_keepsRangeInsideVideo() {
        assertEquals(3_000L to 5_000L, FfmpegCommands.clampTrim(3_000, 9_000, 5_000))
    }

    @Test
    fun clampTrim_negativeStartBecomesZero() {
        assertEquals(0L to 4_000L, FfmpegCommands.clampTrim(-500, 4_000, 8_000))
    }

    @Test
    fun clampTrim_emptyRangeGetsMinimumLength() {
        val (s, e) = FfmpegCommands.clampTrim(2_000, 2_000, 8_000)
        assertTrue(e - s >= FfmpegCommands.MIN_DURATION_MS)
    }

    @Test
    fun qualityLadder_isNonEmptyAndStrictlyDecreasingInQuality() {
        val q = FfmpegCommands.qualityLadder.map { it.second }
        assertTrue(q.isNotEmpty())
        assertTrue(q.zipWithNext().all { (a, b) -> b < a })
    }

    @Test
    fun webpCommand_cropMode() {
        val cmd = FfmpegCommands.buildWebpCommand("in.mp4", "out.webp", 1_500, 4_000, 15, 60, FitMode.CROP)
            .joinToString(" ")
        assertTrue(cmd.contains("-c:v libwebp_anim"))
        assertTrue(cmd.contains("-loop 0"))
        assertTrue(cmd.contains("-an"))
        assertTrue(cmd.contains("-ss 1.500"))
        assertTrue(cmd.contains("-t 4.000"))
        assertTrue(cmd.contains("fps=15"))
        assertTrue(cmd.contains("crop=512:512"))
        assertTrue(cmd.contains("-q:v 60"))
    }

    @Test
    fun webpCommand_fitModePadsTransparent() {
        val cmd = FfmpegCommands.buildWebpCommand("in.mp4", "out.webp", 0, 4_000, 15, 60, FitMode.FIT)
            .joinToString(" ")
        assertTrue(cmd.contains("pad=512:512"))
        assertTrue(cmd.contains("0x00000000"))
    }

    @Test
    fun webpCommand_neverExceedsTenSeconds() {
        val cmd = FfmpegCommands.buildWebpCommand("in.mp4", "out.webp", 0, 60_000, 15, 60, FitMode.CROP)
            .joinToString(" ")
        assertTrue(cmd.contains("-t 10.000"))
    }

    @Test
    fun audioCommand_matchesWhatsAppSoundRecipe() {
        val cmd = FfmpegCommands.buildAudioCommand("in.mp4", "out.opus", 0, 60_000).joinToString(" ")
        assertTrue(cmd.contains("-c:a libopus"))
        assertTrue(cmd.contains("-b:a 32k"))
        assertTrue(cmd.contains("-ac 1"))
        assertTrue(cmd.contains("aresample=48000:async=1:first_pts=0"))
        assertTrue(cmd.contains("-map_metadata -1"))
        assertTrue(cmd.contains("-vn"))
        assertTrue(cmd.contains("-t 10.000"))
    }

    @Test
    fun trayCommand_makesSingle96pxFrame() {
        val cmd = FfmpegCommands.buildTrayFrameCommand("in.mp4", "tray.png", 1_000, FitMode.CROP)
            .joinToString(" ")
        assertTrue(cmd.contains("-frames:v 1"))
        assertTrue(cmd.contains("crop=96:96"))
    }

    @Test
    fun webpCommand_usesFastCompressionLevel() {
        val cmd = FfmpegCommands.buildWebpCommand("in.mp4", "out.webp", 0, 4_000, 15, 60, FitMode.CROP)
            .joinToString(" ")
        assertTrue(cmd.contains("-compression_level 4"))
    }

    @Test
    fun nextLadderIndex_stepsOnceWhenSlightlyTooBig() {
        assertEquals(1, FfmpegCommands.nextLadderIndex(0, sizeBytes = 600 * 1024L, limit = 500 * 1024L))
    }

    @Test
    fun nextLadderIndex_skipsAheadWhenFarTooBig() {
        assertEquals(2, FfmpegCommands.nextLadderIndex(0, sizeBytes = 1_300 * 1024L, limit = 500 * 1024L))
    }

    @Test
    fun nextLadderIndex_neverRunsPastLastStep() {
        val last = FfmpegCommands.qualityLadder.lastIndex
        assertEquals(last, FfmpegCommands.nextLadderIndex(last - 1, sizeBytes = 5_000 * 1024L, limit = 500 * 1024L))
    }
}
