package com.monosticker.app.ui.components

import com.monosticker.app.data.PackIssue
import com.monosticker.app.data.StickerPack

/** Plain-language reason the pack can't be added yet, in the app's voice. */
fun PackIssue.message(pack: StickerPack): String = when (this) {
    is PackIssue.TooFew -> {
        val missing = min - pack.stickers.size
        "Add ${plural(missing, "more sticker", "more stickers")}. WhatsApp needs at least $min per pack."
    }
    is PackIssue.TooMany -> "This pack has ${pack.stickers.size} stickers. Remove some to get down to $max."
    PackIssue.MissingTray -> "The pack has no icon yet. Add a sticker to create one."
    is PackIssue.FileTooLarge -> "A sticker is larger than ${limit / 1024} KB. Delete it and remake it from a shorter clip."
    is PackIssue.SoundInvalid -> "A sticker's sound isn't valid. Delete that sticker and make it again."
}

fun stickerCountLabel(pack: StickerPack): String {
    val kind = if (pack.type == com.monosticker.app.data.PackType.ANIMATED) "animated" else "photo"
    return plural(pack.stickers.size, "$kind sticker", "$kind stickers")
}

/** "1 sticker", "3 stickers". */
fun plural(count: Int, one: String, many: String): String = "$count ${if (count == 1) one else many}"
