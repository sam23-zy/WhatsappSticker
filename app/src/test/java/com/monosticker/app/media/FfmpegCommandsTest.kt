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
    fun webpFromIntermediate_usesFastCompressionLevel() {
        val cmd = FfmpegCommands.buildWebpFromIntermediate("mid.nut", "out.webp", 15, 60, sample = false)
            .joinToString(" ")
        assertTrue(cmd.contains("-compression_level 2"))
        assertTrue(cmd.contains("-c:v libwebp_anim"))
        assertTrue(cmd.contains("-loop 0"))
        assertTrue(cmd.contains("fps=15"))
        assertTrue(!cmd.contains("select"))
    }

    @Test
    fun webpSample_selectsSpreadChunks() {
        val cmd = FfmpegCommands.buildWebpFromIntermediate("mid.nut", "out.webp", 12, 40, sample = true)
            .joinToString(" ")
        assertTrue(cmd.contains("select="))
        assertTrue(cmd.contains("fps=12"))
    }

    @Test
    fun intermediate_cropIsOpaqueRawVideoAt15fps() {
        val cmd = FfmpegCommands.buildIntermediateCommand("in.mp4", "mid.nut", 1_000, 5_000, FitMode.CROP, null)
            .joinToString(" ")
        assertTrue(cmd.contains("-c:v rawvideo"))
        assertTrue(cmd.contains("-pix_fmt yuv420p"))
        assertTrue(cmd.contains("fps=15"))
        assertTrue(cmd.contains("crop=512:512"))
        assertTrue(cmd.contains("-an"))
        assertTrue(cmd.contains("-t 5.000"))
    }

    @Test
    fun intermediate_fitKeepsAlpha() {
        val cmd = FfmpegCommands.buildIntermediateCommand("in.mp4", "mid.nut", 0, 5_000, FitMode.FIT, null)
            .joinToString(" ")
        assertTrue(cmd.contains("-pix_fmt yuva420p"))
    }

    @Test
    fun intermediate_putsHardwareDecoderBeforeInput() {
        val args = FfmpegCommands.buildIntermediateCommand("in.mp4", "mid.nut", 0, 5_000, FitMode.CROP, "hevc_mediacodec")
        val dec = args.indexOf("hevc_mediacodec")
        assertTrue(dec > 0 && args[dec - 1] == "-c:v" && dec < args.indexOf("-i"))
    }

    @Test
    fun hardwareDecoderFor_mapsCommonCodecs() {
        assertEquals("h264_mediacodec", FfmpegCommands.hardwareDecoderFor("h264"))
        assertEquals("hevc_mediacodec", FfmpegCommands.hardwareDecoderFor("hevc"))
        assertEquals("vp9_mediacodec", FfmpegCommands.hardwareDecoderFor("vp9"))
        assertEquals(null, FfmpegCommands.hardwareDecoderFor("prores"))
        assertEquals(null, FfmpegCommands.hardwareDecoderFor(null))
    }

    @Test
    fun sampledDuration_isOneFifthOfLongClips() {
        assertEquals(2_000L, FfmpegCommands.sampledDurationMs(10_000))
    }

    @Test
    fun sampledDuration_coversShortClipsWhole() {
        assertEquals(400L, FfmpegCommands.sampledDurationMs(400))
        assertEquals(500L, FfmpegCommands.sampledDurationMs(1_000))
    }

    @Test
    fun firstFittingStep_findsSmallestFittingIndexWithFewProbes() {
        val sizes = FfmpegCommands.qualityLadder.indices.map { 1_400_000L - it * 110_000L }
        var probes = 0
        val idx = FfmpegCommands.firstFittingStep(limit = 500_000L) { i -> probes++; sizes[i] }
        assertEquals(sizes.indexOfFirst { it <= 500_000L * 0.92 }, idx)
        assertTrue("probes=$probes", probes <= 4)
    }

    @Test
    fun firstFittingStep_returnsLastStepWhenNothingFits() {
        val idx = FfmpegCommands.firstFittingStep(limit = 10L) { 1_000_000L }
        assertEquals(FfmpegCommands.qualityLadder.lastIndex, idx)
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
