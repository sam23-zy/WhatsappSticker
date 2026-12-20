package com.monosticker.app.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import com.antonkarpenko.ffmpegkit.FFmpegKit
import com.antonkarpenko.ffmpegkit.FFmpegKitConfig
import com.antonkarpenko.ffmpegkit.FFprobeKit
import com.antonkarpenko.ffmpegkit.ReturnCode
import com.monosticker.app.data.PackValidator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

data class VideoInfo(val durationMs: Long, val hasAudio: Boolean)

/** Turns a picked video into a 512×512 animated WebP (≤500 KB) plus an optional Opus sound (≤256 KB). */
class VideoStickerMaker(private val context: Context) {

    suspend fun probe(uri: Uri): VideoInfo = withContext(Dispatchers.IO) {
        val info = FFprobeKit.getMediaInformation(FFmpegKitConfig.getSafParameterForRead(context, uri))
            ?.mediaInformation
        val durationMs = ((info?.duration?.toDoubleOrNull() ?: 0.0) * 1000).toLong()
        val hasAudio = info?.streams.orEmpty().any { it.type == "audio" }
        VideoInfo(durationMs, hasAudio)
    }

    /** [onProgress] receives 0f..1f. */
    suspend fun make(
        uri: Uri,
        startMs: Long,
        endMs: Long,
        mode: FitMode,
        withSound: Boolean,
        onProgress: (Float) -> Unit = {},
    ): Result<MadeSticker> = withContext(Dispatchers.IO) {
        runCatching {
            val work = File(context.cacheDir, "work/${UUID.randomUUID()}").apply { mkdirs() }
            val info = probe(uri)
            val (start, end) = FfmpegCommands.clampTrim(startMs, endMs, info.durationMs)
            val dur = end - start

            onProgress(0.05f)
            val sticker = File(work, "sticker.webp")
            var step = 0
            val ladder = FfmpegCommands.qualityLadder
            while (true) {
                val (fps, quality) = ladder[step]
                run(FfmpegCommands.buildWebpCommand(input(uri), sticker.path, start, dur, fps, quality, mode))
                if (sticker.length() in 1..PackValidator.MAX_ANIMATED) break
                if (step == ladder.lastIndex) {
                    throw StickerMakeException("Video terlalu ramai untuk muat di 500 KB. Coba potong lebih pendek.")
                }
                step = FfmpegCommands.nextLadderIndex(step, sticker.length(), PackValidator.MAX_ANIMATED)
                onProgress(0.05f + 0.6f * step / ladder.size)
            }
            onProgress(0.7f)

            val sound = if (withSound && info.hasAudio) {
                val out = File(work, "sound.opus")
                run(FfmpegCommands.buildAudioCommand(input(uri), out.path, start, dur))
                out.takeIf { it.length() in 1..PackValidator.MAX_SOUND }
                    ?: throw StickerMakeException("Suara tidak bisa diproses.")
            } else {
                null
            }
            onProgress(0.9f)

            val tray = File(work, "tray.png")
            run(FfmpegCommands.buildTrayFrameCommand(input(uri), tray.path, start, mode))
            val finalTray = shrinkTray(tray)
            onProgress(1f)
            MadeSticker(sticker, sound, finalTray)
        }
    }

    private fun input(uri: Uri): String =
        if (uri.scheme == "file") uri.path!! else FFmpegKitConfig.getSafParameterForRead(context, uri)

    private fun run(args: List<String>) {
        val session = FFmpegKit.executeWithArguments(args.toTypedArray())
        if (!ReturnCode.isSuccess(session.returnCode)) {
            throw StickerMakeException("Konversi gagal (${session.returnCode}).")
        }
    }

    private fun shrinkTray(png: File): File {
        if (png.length() <= PackValidator.MAX_TRAY) return png
        val bmp = BitmapFactory.decodeFile(png.path) ?: return png
        val webp = File(png.parentFile, "tray.webp")
        @Suppress("DEPRECATION")
        val format = if (Build.VERSION.SDK_INT >= 30) Bitmap.CompressFormat.WEBP_LOSSY else Bitmap.CompressFormat.WEBP
        webp.outputStream().use { bmp.compress(format, 80, it) }
        png.delete()
        return webp
    }
}
