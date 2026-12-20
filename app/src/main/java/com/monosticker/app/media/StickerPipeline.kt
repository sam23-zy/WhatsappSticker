package com.monosticker.app.media

import com.monosticker.app.data.PackValidator
import java.io.File

/**
 * The video-to-sticker steps, independent of how FFmpeg is run ([exec] returns success),
 * so the same logic runs on the phone (FFmpegKit) and in tests (desktop ffmpeg).
 */
class StickerPipeline(private val exec: (List<String>) -> Boolean, private val workDir: File) {

    init { workDir.mkdirs() }

    /** Single clip, no tools: kept for the simple path and its tests. */
    fun makeAnimated(
        input: String,
        startMs: Long,
        durMs: Long,
        mode: FitMode,
        hardwareDecoder: String?,
        onProgress: (Float) -> Unit = {},
    ): File = makeAnimatedFromClips(
        listOf(ClipSpec({ input }, startMs, durMs, hasAudio = false, hardwareDecoder)),
        mode, EditTools(), fontFile = null, onProgress = onProgress,
    )

    /**
     * 1. decode each cut once to a 512×512 raw intermediate (hardware decoder first, software fallback),
     *    rotated and flipped;
     * 2. merge them with speed, boomerang, effect and caption (skipped for one plain clip);
     * 3. binary-search the quality ladder with cheap sampled encodes;
     * 4. one full encode, stepping down only if the estimate was optimistic.
     *
     * When [trayOut] is given, the pack icon is cut from the merged frames, edits included.
     */
    fun makeAnimatedFromClips(
        clips: List<ClipSpec>,
        mode: FitMode,
        tools: EditTools,
        fontFile: File?,
        onProgress: (Float) -> Unit = {},
        trayOut: File? = null,
    ): File {
        require(clips.isNotEmpty())
        val sourceBudget = tools.sourceBudgetMs(FfmpegCommands.MAX_DURATION_MS)
        val parts = clips.mapIndexed { i, clip ->
            val part = File(workDir, "clip$i.nut")
            decode(clip, part, mode, tools, sourceBudget)
            onProgress(0.3f * (i + 1) / clips.size)
            part
        }
        val mid: File
        if (clips.size == 1 && !tools.needsCompose) {
            mid = parts.single()
        } else {
            mid = File(workDir, "mid.nut")
            val text = tools.text.trim().takeIf { it.isNotEmpty() && fontFile != null }?.let { caption ->
                File(workDir, "caption.txt").apply { writeText(caption) }
            }
            check(
                exec(
                    FfmpegCommands.buildComposeCommand(
                        parts.map { it.path }, mid.path, tools, mode, fontFile?.path, text?.path,
                    ),
                ) && mid.length() > 0,
            ) { "Couldn't merge the clips." }
            parts.forEach { it.delete() }
        }
        onProgress(0.4f)
        val durMs = tools.outputMs(clips.sumOf { it.durMs }).coerceIn(1, FfmpegCommands.MAX_DURATION_MS)

        if (trayOut != null) {
            check(exec(FfmpegCommands.buildTrayFromIntermediateCommand(mid.path, trayOut.path, durMs / 3)) && trayOut.length() > 0) {
                "Couldn't make the pack icon."
            }
        }
        return encode(mid, durMs, onProgress).also { mid.delete() }
    }

    private fun decode(clip: ClipSpec, out: File, mode: FitMode, tools: EditTools, maxDurMs: Long) {
        fun attempt(hw: String?) = exec(
            FfmpegCommands.buildIntermediateCommand(
                clip.input(), out.path, clip.startMs, clip.durMs, mode, hw, tools.rotation, tools.flip, maxDurMs,
            ),
        ) && out.length() > 0
        if (clip.hardwareDecoder != null && attempt(clip.hardwareDecoder)) return
        out.delete()
        check(attempt(null)) { "Couldn't read this video." }
    }

    private fun encode(mid: File, durMs: Long, onProgress: (Float) -> Unit): File {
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
        onProgress(0.65f)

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
        onProgress(0.95f)
        return out
    }

    /**
     * The clips' sound joined in order (silence for clips without any), following speed and boomerang.
     * Null when no clip has sound.
     */
    fun makeSoundFromClips(clips: List<ClipSpec>, tools: EditTools): File? {
        if (clips.none { it.hasAudio }) return null
        val parts = clips.mapIndexed { i, clip ->
            val wav = File(workDir, "audio$i.wav")
            val ok = clip.hasAudio &&
                exec(FfmpegCommands.buildClipAudioCommand(clip.input(), wav.path, clip.startMs, clip.durMs)) &&
                wav.length() > 0
            if (!ok) {
                check(exec(FfmpegCommands.buildSilenceCommand(wav.path, clip.durMs)) && wav.length() > 0) {
                    "Couldn't process the sound."
                }
            }
            wav
        }
        val out = File(workDir, "sound.opus")
        val ok = exec(FfmpegCommands.buildComposeAudioCommand(parts.map { it.path }, out.path, tools))
        parts.forEach { it.delete() }
        check(ok && out.length() in 1..PackValidator.MAX_SOUND) { "Couldn't process the sound." }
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
