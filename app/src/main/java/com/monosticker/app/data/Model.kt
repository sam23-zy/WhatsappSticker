package com.monosticker.app.data

import kotlinx.serialization.Serializable

/** WhatsApp forbids mixing static and animated stickers inside one pack. */
@Serializable
enum class PackType { STATIC, ANIMATED }

@Serializable
data class Sticker(
    val id: String,
    val fileName: String,
    val soundFileName: String? = null,
    val emojis: List<String> = listOf("🙂"),
)

@Serializable
data class StickerPack(
    val id: String,
    val name: String,
    val publisher: String,
    val type: PackType,
    val trayFileName: String? = null,
    val stickers: List<Sticker> = emptyList(),
    /** Must be bumped whenever a sticker or a sound changes, so WhatsApp refreshes its cache. */
    val imageDataVersion: Int = 1,
)
