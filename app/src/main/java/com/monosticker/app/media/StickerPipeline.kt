package com.monosticker.app.media

import com.monosticker.app.data.PackValidator
import java.io.File

/**
 * The video-to-sticker steps, independent of how FFmpeg is run ([exec] returns success),
 * so the same logic runs on the phone (FFmpegKit) and in tests (desktop ffmpeg).
 */
class StickerPipeline(private val exec: (List<String>) -> Boolean, private val workDir: File) {

    init { workDir.mkdirs() }

    /**
     * 1. decode the cut once to a 512×512 raw intermediate (hardware decoder first, software fallback);
     * 2. binary-search the quality ladder with cheap sampled encodes;
     * 3. one full encode, stepping down only if the estimate was optimistic.
     */
    fun makeAnimated(
        input: String,
        startMs: Long,
        durMs: Long,
        mode: FitMode,
        hardwareDecoder: String?,
        onProgress: (Float) -> Unit = {},
    ): File {
        val mid = File(workDir, "mid.nut")
        val decoded = hardwareDecoder != null &&
            exec(FfmpegCommands.buildIntermediateCommand(input, mid.path, startMs, durMs, mode, hardwareDecoder)) &&
            mid.length() > 0
        if (!decoded) {
            mid.delete()
            check(exec(FfmpegCommands.buildIntermediateCommand(input, mid.path, startMs, durMs, mode, null)) && mid.length() > 0) {
                "Couldn't read this video."
            }
        }
        onProgress(0.35f)

        val limit = PackValidator.MAX_ANIMATED
        val sample = File(workDir, "sample.webp")
        val sampledMs = FfmpegCommands.sampledDurationMs(durMs).coerceAtLeast(1)
        val ladder = FfmpegCommands.qualityLadder
        var step = FfmpegCommands.firstFittingStep(limit) { i ->
            val (fps, q) = ladder[i]
            if (!exec(FfmpegCommands.buildWebpFromIntermediate(mid.path, sample.path, fps, q, sample = true))) {
                Long.MAX_VALUE
            } else {
                sample.length() * durMs / sampledMs
            }
        }
        sample.delete()
        onProgress(0.6f)

        val out = File(workDir, "sticker.webp")
        while (true) {
            val (fps, q) = ladder[step]
            check(exec(FfmpegCommands.buildWebpFromIntermediate(mid.path, out.path, fps, q, sample = false))) {
                "Couldn't convert this video."
            }
            if (out.length() in 1..limit) break
            check(step < ladder.lastIndex) { "This clip is too busy to fit in 500 KB. Try a shorter cut." }
            step = FfmpegCommands.nextLadderIndex(step, out.length(), limit)
        }
        mid.delete()
        onProgress(0.95f)
        return out
    }

    fun makeSound(input: String, startMs: Long, durMs: Long): File {
        val out = File(workDir, "sound.opus")
        check(exec(FfmpegCommands.buildAudioCommand(input, out.path, startMs, durMs)) && out.length() in 1..PackValidator.MAX_SOUND) {
            "Couldn't process the sound."
        }
        return out
    }

    fun makeTray(input: String, atMs: Long, mode: FitMode): File {
        val out = File(workDir, "tray.png")
        check(exec(FfmpegCommands.buildTrayFrameCommand(input, out.path, atMs, mode)) && out.length() > 0) {
            "Couldn't make the pack icon."
        }
        return out
    }
}
