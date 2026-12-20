package com.monosticker.app.media

import java.util.Locale

enum class FitMode { CROP, FIT }

/**
 * Builds FFmpeg argument lists (no shell quoting needed) for WhatsApp stickers:
 * 512×512 animated WebP, mono Ogg/Opus sound and a 96×96 tray frame.
 */
object FfmpegCommands {
    const val MAX_DURATION_MS = 10_000L
    const val MIN_DURATION_MS = 500L
    const val STICKER_SIZE = 512
    const val TRAY_SIZE = 96

    /** (fps, quality) tried in order until the WebP fits in 500 KB. */
    val qualityLadder: List<Pair<Int, Int>> = listOf(
        15 to 75, 15 to 60, 12 to 50, 12 to 40, 10 to 30, 10 to 22, 8 to 15, 6 to 8,
    )

    /** Next ladder step after an attempt of [sizeBytes]; skips a step when far over the limit. */
    fun nextLadderIndex(current: Int, sizeBytes: Long, limit: Long): Int {
        val jump = if (sizeBytes > limit * 2) 2 else 1
        return (current + jump).coerceAtMost(qualityLadder.lastIndex)
    }

    fun clampTrim(startMs: Long, endMs: Long, durationMs: Long): Pair<Long, Long> {
        if (durationMs <= MIN_DURATION_MS) return 0L to durationMs.coerceAtLeast(0)
        val start = startMs.coerceIn(0, durationMs - MIN_DURATION_MS)
        var end = endMs.coerceIn(start, minOf(durationMs, start + MAX_DURATION_MS))
        if (end - start < MIN_DURATION_MS) end = minOf(durationMs, start + MIN_DURATION_MS)
        return start to end
    }

    fun buildWebpCommand(
        input: String,
        output: String,
        startMs: Long,
        durMs: Long,
        fps: Int,
        quality: Int,
        mode: FitMode,
    ): List<String> = listOf(
        "-y", "-ss", secs(startMs), "-t", secs(durMs.coerceAtMost(MAX_DURATION_MS)), "-i", input,
        "-vf", "fps=$fps," + frame(STICKER_SIZE, mode),
        "-c:v", "libwebp_anim", "-lossless", "0", "-compression_level", "4",
        "-q:v", quality.toString(), "-loop", "0", "-an", "-map_metadata", "-1",
        output,
    )

    fun buildAudioCommand(input: String, output: String, startMs: Long, durMs: Long): List<String> = listOf(
        "-y", "-ss", secs(startMs), "-t", secs(durMs.coerceAtMost(MAX_DURATION_MS)), "-i", input,
        "-vn", "-ac", "1", "-af", "loudnorm,aresample=48000:async=1:first_pts=0",
        "-c:a", "libopus", "-b:a", "32k", "-map_metadata", "-1",
        output,
    )

    fun buildTrayFrameCommand(input: String, output: String, atMs: Long, mode: FitMode): List<String> = listOf(
        "-y", "-ss", secs(atMs), "-i", input, "-frames:v", "1", "-vf", frame(TRAY_SIZE, mode),
        "-map_metadata", "-1", output,
    )

    private fun frame(size: Int, mode: FitMode): String = when (mode) {
        FitMode.CROP -> "scale=$size:$size:force_original_aspect_ratio=increase,crop=$size:$size"
        FitMode.FIT -> "scale=$size:$size:force_original_aspect_ratio=decrease,format=rgba," +
            "pad=$size:$size:(ow-iw)/2:(oh-ih)/2:color=0x00000000"
    }

    private fun secs(ms: Long): String = String.format(Locale.US, "%.3f", ms / 1000.0)
}
