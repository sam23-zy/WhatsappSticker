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
 * Runs StickerPipeline against a desktop ffmpeg (skipped when none is installed),
 * proving the real commands produce what WhatsApp accepts.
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

        val desktopFfmpeg: (List<String>) -> Boolean = { args -> run("ffmpeg", *args.toTypedArray()).first == 0 }

        private lateinit var silentVideo: File
        private val font = File("src/main/res/font/bricolage_extrabold.ttf")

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
            silentVideo = File(tmp.root, "silent.mp4")
            val (code2, log2) = run(
                "ffmpeg", "-y", "-f", "lavfi", "-i", "mandelbrot=size=640x480:rate=25", "-t", "4",
                "-c:v", "libx264", "-pix_fmt", "yuv420p", silentVideo.path,
            )
            assertEquals(log2, 0, code2)
        }

        private fun probe(file: File, entries: String): String =
            run("ffprobe", "-v", "error", "-show_entries", entries, "-of", "default=nw=1:nk=1", file.path).second.trim()
    }

    /** Width and height from the VP8X chunk of an extended (animated) WebP. */
    private fun canvasSize(file: File): Pair<Int, Int> {
        val b = file.readBytes()
        assertEquals("VP8X", String(b, 12, 4, Charsets.US_ASCII))
        fun u24(at: Int) = (b[at].toInt() and 0xFF) or ((b[at + 1].toInt() and 0xFF) shl 8) or ((b[at + 2].toInt() and 0xFF) shl 16)
        return (u24(24) + 1) to (u24(27) + 1)
    }

    private fun clip(f: File, start: Long, dur: Long, audio: Boolean) = ClipSpec({ f.path }, start, dur, audio, null)

    @Test
    fun twoClipsWithAllTools_makeOneValidSticker() {
        val p = pipeline()
        val tools = EditTools(speed = 1.5f, effect = VideoEffect.MONO, rotation = 90, flip = true, boomerang = true, text = "LOL 100%", textPosition = TextPosition.TOP)
        val out = p.makeAnimatedFromClips(
            listOf(clip(video, 1_000, 3_000, true), clip(silentVideo, 0, 2_000, false)),
            FitMode.CROP, tools, font,
        )
        assertTrue("size ${out.length()}", out.length() in 1..500 * 1024L)
        assertEquals(512 to 512, canvasSize(out))
    }

    @Test
    fun soundFromClips_fillsSilentClipAndFollowsSpeed() {
        val tools = EditTools(speed = 2f, boomerang = true)
        val out = pipeline().makeSoundFromClips(
            listOf(clip(video, 0, 6_000, true), clip(silentVideo, 0, 4_000, false)), tools,
        )!!
        assertTrue(out.length() in 1..256 * 1024L)
        // (6 s + 4 s) / 2x speed, twice for boomerang = 10 s
        assertEquals(10.0, probe(out, "format=duration").toDouble(), 0.3)
    }

    @Test
    fun soundFromClips_isNullWhenNoClipHasAudio() {
        assertEquals(null, pipeline().makeSoundFromClips(listOf(clip(silentVideo, 0, 2_000, false)), EditTools()))
    }

    private fun pipeline() = StickerPipeline(desktopFfmpeg, tmp.newFolder())

    @Test
    fun animated_isAnimated512StickerUnder500KB() {
        val out = pipeline().makeAnimated(video.path, 0, 10_000, FitMode.CROP, hardwareDecoder = null)
        assertTrue("size ${out.length()}", out.length() in 1..500 * 1024L)
        val bytes = out.readBytes().toString(Charsets.ISO_8859_1)
        assertTrue(bytes.startsWith("RIFF") && bytes.contains("WEBP"))
        assertTrue("not animated", bytes.contains("ANIM"))
        assertEquals(512 to 512, canvasSize(out))
    }

    @Test
    fun animated_usesMostOfTheBudget() {
        val out = pipeline().makeAnimated(video.path, 0, 10_000, FitMode.CROP, hardwareDecoder = null)
        // A good fit, not a needlessly blurry one.
        assertTrue("size ${out.length()}", out.length() >= 250 * 1024L)
    }

    @Test
    fun animated_fallsBackToSoftwareWhenHardwareDecoderFails() {
        val out = pipeline().makeAnimated(video.path, 0, 3_000, FitMode.FIT, hardwareDecoder = "no_such_decoder")
        assertTrue(out.length() in 1..500 * 1024L)
    }

    @Test
    fun sound_isMonoOpusUnder256KBAndTenSeconds() {
        val out = pipeline().makeSound(video.path, 0, 12_000)
        assertTrue(out.length() in 1..256 * 1024L)
        assertEquals("opus", probe(out, "stream=codec_name"))
        assertEquals("1", probe(out, "stream=channels"))
        assertTrue(probe(out, "format=duration").toDouble() <= 10.05)
    }

    @Test
    fun tray_is96pxPngUnder50KB() {
        val out = pipeline().makeTray(video.path, 500, FitMode.CROP)
        assertEquals("96\n96", probe(out, "stream=width,height").replace("\r", ""))
        assertTrue(out.length() <= 50 * 1024L)
    }
}
