package com.monosticker.app.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.BeforeClass
import org.junit.ClassRule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Runs the generated arguments through a desktop ffmpeg (skipped when none is installed),
 * proving the commands produce what WhatsApp accepts.
 */
class FfmpegCommandsIntegrationTest {

    companion object {
        @get:ClassRule @JvmStatic val tmp = TemporaryFolder()
        private lateinit var video: File

        private fun run(vararg args: String): Pair<Int, String> {
            val p = ProcessBuilder(*args).redirectErrorStream(true).start()
            val out = p.inputStream.bufferedReader().readText()
            p.waitFor(120, TimeUnit.SECONDS)
            return p.exitValue() to out
        }

        private fun hasFfmpeg(): Boolean = try {
            run("ffmpeg", "-hide_banner", "-encoders").second.let { "libwebp_anim" in it && "libopus" in it }
        } catch (e: Exception) {
            false
        }

        @BeforeClass @JvmStatic
        fun makeVideo() {
            assumeTrue(hasFfmpeg())
            video = File(tmp.root, "clip.mp4")
            val (code, log) = run(
                "ffmpeg", "-y", "-f", "lavfi", "-i", "testsrc2=size=1280x720:rate=30:duration=12",
                "-f", "lavfi", "-i", "sine=frequency=440:duration=12",
                "-c:v", "libx264", "-pix_fmt", "yuv420p", "-c:a", "aac", "-shortest", video.path,
            )
            assertEquals(log, 0, code)
        }

        private fun probe(file: File, entries: String): String =
            run("ffprobe", "-v", "error", "-show_entries", entries, "-of", "default=nw=1:nk=1", file.path).second.trim()
    }

    @Test
    fun webpLadder_producesAnimated512StickerUnder500KB() {
        val out = File(tmp.root, "s.webp")
        val (start, end) = FfmpegCommands.clampTrim(0, 12_000, 12_000)
        val ok = FfmpegCommands.qualityLadder.any { (fps, q) ->
            val args = FfmpegCommands.buildWebpCommand(video.path, out.path, start, end - start, fps, q, FitMode.CROP)
            run("ffmpeg", *args.toTypedArray()).first == 0 && out.length() in 1..500 * 1024L
        }
        assertTrue("no ladder step reached 500 KB, last size ${out.length()}", ok)
        val header = out.readBytes().copyOfRange(0, 64).toString(Charsets.ISO_8859_1)
        assertTrue(header.startsWith("RIFF") && header.contains("WEBP"))
        assertTrue("not animated", out.readBytes().toString(Charsets.ISO_8859_1).contains("ANIM"))
    }

    @Test
    fun fitMode_producesWebp() {
        val out = File(tmp.root, "fit.webp")
        val args = FfmpegCommands.buildWebpCommand(video.path, out.path, 0, 2_000, 10, 40, FitMode.FIT)
        assertEquals(0, run("ffmpeg", *args.toTypedArray()).first)
        assertTrue(out.length() > 0)
    }

    @Test
    fun audio_isMonoOpusUnder256KBAndTenSeconds() {
        val out = File(tmp.root, "s.opus")
        val args = FfmpegCommands.buildAudioCommand(video.path, out.path, 0, 12_000)
        val (code, log) = run("ffmpeg", *args.toTypedArray())
        assertEquals(log, 0, code)
        assertTrue(out.length() in 1..256 * 1024L)
        assertEquals("opus", probe(out, "stream=codec_name"))
        assertEquals("1", probe(out, "stream=channels"))
        assertTrue(probe(out, "format=duration").toDouble() <= 10.05)
    }

    @Test
    fun tray_is96pxPng() {
        val out = File(tmp.root, "tray.png")
        val args = FfmpegCommands.buildTrayFrameCommand(video.path, out.path, 500, FitMode.CROP)
        assertEquals(0, run("ffmpeg", *args.toTypedArray()).first)
        assertEquals("96\n96", probe(out, "stream=width,height").replace("\r", ""))
        assertTrue(out.length() <= 50 * 1024L)
    }
}
