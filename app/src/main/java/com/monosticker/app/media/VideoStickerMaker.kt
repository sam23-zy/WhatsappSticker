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
import com.monosticker.app.R
import com.monosticker.app.data.PackValidator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

data class VideoInfo(val durationMs: Long, val hasAudio: Boolean, val videoCodec: String?)

/** The part of one picked video that goes into the sticker. */
data class ClipCut(val uri: Uri, val startMs: Long, val endMs: Long)

/** Turns picked videos into one 512×512 animated WebP (≤500 KB) plus an optional Opus sound (≤256 KB). */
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

    /**
     * Merges [cuts] in order with [tools] applied. [onProgress] receives 0f..1f.
     * The sound runs alongside the video encode; the pack icon is cut from the edited frames.
     */
    suspend fun make(
        cuts: List<ClipCut>,
        mode: FitMode,
        tools: EditTools,
        withSound: Boolean,
        onProgress: (Float) -> Unit = {},
    ): Result<MadeSticker> = withContext(Dispatchers.IO) {
        runCatching {
            require(cuts.isNotEmpty()) { "Pick at least one video." }
            val specs = cuts.map { cut ->
                val info = probe(cut.uri)
                val start = cut.startMs.coerceIn(0, maxOf(0, info.durationMs - FfmpegCommands.MIN_DURATION_MS))
                val end = cut.endMs.coerceIn(start + 1, maxOf(start + 1, info.durationMs))
                ClipSpec({ input(cut.uri) }, start, end - start, info.hasAudio, FfmpegCommands.hardwareDecoderFor(info.videoCodec))
            }
            val work = File(context.cacheDir, "work/${UUID.randomUUID()}")
            // Separate folders so the parallel jobs never share a file.
            fun pipeline(sub: String) = StickerPipeline(::run, File(work, sub))
            val font = if (tools.text.isNotBlank()) captionFont() else null
            onProgress(0.05f)

            coroutineScope {
                val sound = async { if (withSound) pipeline("sound").makeSoundFromClips(specs, tools) else null }
                val video = pipeline("video")
                val trayPng = File(work, "video/tray.png")
                val sticker = video.makeAnimatedFromClips(specs, mode, tools, font, onProgress, trayOut = trayPng)
                MadeSticker(sticker, sound.await(), shrinkTray(trayPng)).also { onProgress(1f) }
            }
        }.recoverCatching { e ->
            throw StickerMakeException(e.message ?: "Couldn't make the sticker.")
        }
    }

    /** The app's display font as a file FFmpeg's drawtext can open. */
    private fun captionFont(): File {
        val file = File(context.cacheDir, "caption_font.ttf")
        if (file.length() == 0L) {
            context.resources.openRawResource(R.font.bricolage_extrabold).use { inp ->
                file.outputStream().use { inp.copyTo(it) }
            }
        }
        return file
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
