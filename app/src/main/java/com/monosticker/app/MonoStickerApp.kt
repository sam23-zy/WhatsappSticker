package com.monosticker.app

import android.app.Application
import com.monosticker.app.data.StickerRepository

class MonoStickerApp : Application() {
    val repository: StickerRepository by lazy { StickerRepository(filesDir) }
}
