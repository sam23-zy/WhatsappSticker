package com.monosticker.app.data

sealed interface PackIssue {
    data class TooFew(val min: Int) : PackIssue
    data class TooMany(val max: Int) : PackIssue
    data object MissingTray : PackIssue
    data class FileTooLarge(val fileName: String, val limit: Long) : PackIssue
    data class SoundInvalid(val fileName: String) : PackIssue
}

/**
 * The rules WhatsApp applies when a pack is imported. WhatsApp rejects the whole pack
 * if any one of them fails, so the app checks them all before handing the pack over.
 */
object PackValidator {
    const val MIN_STICKERS = 3
    const val MAX_STICKERS = 30
    const val MAX_STATIC = 100 * 1024L
    const val MAX_ANIMATED = 500 * 1024L
    const val MAX_TRAY = 50 * 1024L
    const val MAX_SOUND = 256 * 1024L
    const val MAX_SOUND_NAME = 128

    fun validate(pack: StickerPack, sizeOf: (String) -> Long): List<PackIssue> {
        val issues = mutableListOf<PackIssue>()
        val count = pack.stickers.size
        if (count < MIN_STICKERS) issues += PackIssue.TooFew(MIN_STICKERS)
        if (count > MAX_STICKERS) issues += PackIssue.TooMany(MAX_STICKERS)

        val tray = pack.trayFileName
        if (tray == null) {
            issues += PackIssue.MissingTray
        } else if (sizeOf(tray) > MAX_TRAY) {
            issues += PackIssue.FileTooLarge(tray, MAX_TRAY)
        }

        val stickerLimit = if (pack.type == PackType.ANIMATED) MAX_ANIMATED else MAX_STATIC
        for (sticker in pack.stickers) {
            if (sizeOf(sticker.fileName) > stickerLimit) {
                issues += PackIssue.FileTooLarge(sticker.fileName, stickerLimit)
            }
            val sound = sticker.soundFileName ?: continue
            if (!isValidSoundName(sound) || sizeOf(sound) > MAX_SOUND) {
                issues += PackIssue.SoundInvalid(sound)
            }
        }
        return issues
    }

    fun isValidSoundName(name: String): Boolean =
        name.isNotBlank() &&
            name.length <= MAX_SOUND_NAME &&
            !name.contains('/') &&
            !name.contains("..") &&
            (name.endsWith(".opus") || name.endsWith(".m4a"))
}
