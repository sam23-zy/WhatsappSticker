package com.monosticker.app

import android.app.Application
import android.content.Context
import android.os.Build
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.gif.AnimatedImageDecoder
import coil3.video.VideoFrameDecoder
import com.monosticker.app.data.StickerRepository

class MonoStickerApp : Application(), SingletonImageLoader.Factory {
    val repository: StickerRepository by lazy { StickerRepository(filesDir) }

    /** Animated WebP plays in the app from Android 9; older devices show the first frame. */
    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader.Builder(context)
            .components {
                if (Build.VERSION.SDK_INT >= 28) add(AnimatedImageDecoder.Factory())
                add(VideoFrameDecoder.Factory())
            }
            .build()
}

val Context.repository: StickerRepository get() = (applicationContext as MonoStickerApp).repository
