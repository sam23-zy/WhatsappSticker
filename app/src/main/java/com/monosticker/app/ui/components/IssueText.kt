package com.monosticker.app.ui.components

import com.monosticker.app.data.PackIssue
import com.monosticker.app.data.StickerPack

/** Plain-language reason the pack can't be added yet, in the app's voice. */
fun PackIssue.message(pack: StickerPack): String = when (this) {
    is PackIssue.TooFew -> {
        val missing = min - pack.stickers.size
        "Tambah $missing stiker lagi. WhatsApp butuh minimal $min stiker per paket."
    }
    is PackIssue.TooMany -> "Paket ini berisi ${pack.stickers.size} stiker. Hapus sampai tersisa $max."
    PackIssue.MissingTray -> "Ikon paket belum ada. Tambahkan satu stiker untuk membuatnya."
    is PackIssue.FileTooLarge -> "Satu stiker lebih besar dari ${limit / 1024} KB. Hapus lalu buat ulang dengan potongan lebih pendek."
    is PackIssue.SoundInvalid -> "Suara salah satu stiker tidak valid. Hapus stiker itu lalu buat ulang."
}

fun stickerCountLabel(pack: StickerPack): String {
    val kind = if (pack.type == com.monosticker.app.data.PackType.ANIMATED) "bergerak" else "biasa"
    return "${pack.stickers.size} stiker $kind"
}
