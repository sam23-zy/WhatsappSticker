package com.monosticker.app.media

import java.io.File

/** Files ready to be handed to StickerRepository.addSticker. */
data class MadeSticker(val sticker: File, val sound: File?, val tray: File)

class StickerMakeException(message: String) : Exception(message)
