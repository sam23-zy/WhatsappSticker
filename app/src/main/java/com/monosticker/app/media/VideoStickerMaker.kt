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
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

data class VideoInfo(val durationMs: Long, val hasAudio: Boolean, val videoCodec: String?)

/** Turns a picked video into a 512×512 animated WebP (≤500 KB) plus an optional Opus sound (≤256 KB). */
class VideoStickerMaker(private val context: Context) {

    suspend fun probe(uri: Uri): VideoInfo = withContext(Dispatchers.IO) {
        val info = FFprobeKit.getMediaInformation(input(uri))?.mediaInformation
        val durationMs = ((info?.duration?.toDoubleOrNull() ?: 0.0) * 1000).toLong()
        val streams = info?.streams.orEmpty()
        VideoInfo(
            durationMs = durationMs,
            hasAudio = streams.any { it.type == "audio" },
            videoCodec = streams.firstOrNull { it.type == "video" }?.codec,
        )
    }

    /** [onProgress] receives 0f..1f. Sound and tray run alongside the video encode. */
    suspend fun make(
        uri: Uri,
        startMs: Long,
        endMs: Long,
        mode: FitMode,
        withSound: Boolean,
        onProgress: (Float) -> Unit = {},
    ): Result<MadeSticker> = withContext(Dispatchers.IO) {
        runCatching {
            val info = probe(uri)
            val (start, end) = FfmpegCommands.clampTrim(startMs, endMs, info.durationMs)
            val dur = end - start
            val work = File(context.cacheDir, "work/${UUID.randomUUID()}")
            // Separate folders so the parallel jobs never share a file.
            fun pipeline(sub: String) = StickerPipeline(::run, File(work, sub))
            onProgress(0.05f)

            coroutineScope {
                val sound = async {
                    if (withSound && info.hasAudio) pipeline("sound").makeSound(input(uri), start, dur) else null
                }
                val tray = async { shrinkTray(pipeline("tray").makeTray(input(uri), start, mode)) }
                val sticker = pipeline("video").makeAnimated(
                    input(uri), start, dur, mode, FfmpegCommands.hardwareDecoderFor(info.videoCodec), onProgress,
                )
                MadeSticker(sticker, sound.await(), tray.await()).also { onProgress(1f) }
            }
        }.recoverCatching { e ->
            throw StickerMakeException(e.message ?: "Couldn't make the sticker.")
        }
    }

    /** A fresh SAF descriptor per command: FFmpegKit closes it when the session ends. */
    private fun input(uri: Uri): String =
        if (uri.scheme == "file") uri.path!! else FFmpegKitConfig.getSafParameterForRead(context, uri)

    private fun run(args: List<String>): Boolean =
        ReturnCode.isSuccess(FFmpegKit.executeWithArguments(args.toTypedArray()).returnCode)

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
