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

    const val INTERMEDIATE_FPS = 15
    const val COMPRESSION_LEVEL = 2

    /** Size-prediction headroom: aim the sampled estimate at 92% of the limit. */
    const val PREDICTION_MARGIN = 0.92

    /** (fps, quality), largest output first. Probed with cheap samples, so steps can be fine. */
    val qualityLadder: List<Pair<Int, Int>> = listOf(
        15 to 82, 15 to 74, 15 to 66, 15 to 58, 15 to 50, 12 to 45, 12 to 38,
        12 to 32, 10 to 27, 10 to 21, 8 to 16, 8 to 11, 6 to 7,
    )

    /** Next ladder step after an attempt of [sizeBytes]; skips a step when far over the limit. */
    fun nextLadderIndex(current: Int, sizeBytes: Long, limit: Long): Int {
        val jump = if (sizeBytes > limit * 2) 2 else 1
        return (current + jump).coerceAtMost(qualityLadder.lastIndex)
    }

    /**
     * Binary search for the first (highest quality) ladder step whose [estimate] fits in
     * [limit] with [PREDICTION_MARGIN]. Assumes estimates shrink down the ladder.
     */
    fun firstFittingStep(limit: Long, estimate: (Int) -> Long): Int {
        val target = (limit * PREDICTION_MARGIN).toLong()
        var lo = 0
        var hi = qualityLadder.lastIndex
        while (lo < hi) {
            val mid = (lo + hi) / 2
            if (estimate(mid) <= target) hi = mid else lo = mid + 1
        }
        return lo
    }

    /** Hardware (MediaCodec) decoder for an ffprobe codec name, or null to decode in software. */
    fun hardwareDecoderFor(codec: String?): String? = when (codec) {
        "h264" -> "h264_mediacodec"
        "hevc" -> "hevc_mediacodec"
        "vp9" -> "vp9_mediacodec"
        "av1" -> "av1_mediacodec"
        "mpeg4" -> "mpeg4_mediacodec"
        else -> null
    }

    private const val SAMPLE_PERIOD_MS = 2_500L
    private const val SAMPLE_CHUNK_MS = 500L

    /** How much of a [durMs] clip the sample keeps: 0.5 s out of every 2.5 s. */
    fun sampledDurationMs(durMs: Long): Long =
        (durMs / SAMPLE_PERIOD_MS) * SAMPLE_CHUNK_MS + minOf(durMs % SAMPLE_PERIOD_MS, SAMPLE_CHUNK_MS)

    /**
     * Decodes the cut once into a small 512×512 raw file that every WebP attempt reads,
     * so the (possibly 4K) source is decoded a single time.
     */
    fun buildIntermediateCommand(
        input: String,
        output: String,
        startMs: Long,
        durMs: Long,
        mode: FitMode,
        hardwareDecoder: String?,
    ): List<String> = buildList {
        add("-y")
        if (hardwareDecoder != null) { add("-c:v"); add(hardwareDecoder) }
        addAll(listOf("-ss", secs(startMs), "-t", secs(durMs.coerceAtMost(MAX_DURATION_MS)), "-i", input))
        addAll(listOf("-vf", "fps=$INTERMEDIATE_FPS," + frame(STICKER_SIZE, mode)))
        addAll(listOf("-an", "-sn", "-c:v", "rawvideo", "-pix_fmt", if (mode == FitMode.FIT) "yuva420p" else "yuv420p"))
        add(output)
    }

    /** Encodes the intermediate to animated WebP; [sample] keeps spread-out chunks for a fast size estimate. */
    fun buildWebpFromIntermediate(input: String, output: String, fps: Int, quality: Int, sample: Boolean): List<String> {
        val chunk = SAMPLE_CHUNK_MS / 1000.0
        val period = SAMPLE_PERIOD_MS / 1000.0
        val filter = if (sample) {
            "select='lt(mod(t,$period),$chunk)',setpts=N/($INTERMEDIATE_FPS*TB),fps=$fps"
        } else {
            "fps=$fps"
        }
        return listOf(
            "-y", "-i", input, "-vf", filter,
            "-c:v", "libwebp_anim", "-lossless", "0", "-compression_level", COMPRESSION_LEVEL.toString(),
            "-q:v", quality.toString(), "-loop", "0", "-an", "-map_metadata", "-1",
            output,
        )
    }

    fun clampTrim(startMs: Long, endMs: Long, durationMs: Long): Pair<Long, Long> {
        if (durationMs <= MIN_DURATION_MS) return 0L to durationMs.coerceAtLeast(0)
        val start = startMs.coerceIn(0, durationMs - MIN_DURATION_MS)
        var end = endMs.coerceIn(start, minOf(durationMs, start + MAX_DURATION_MS))
        if (end - start < MIN_DURATION_MS) end = minOf(durationMs, start + MIN_DURATION_MS)
        return start to end
    }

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
