package com.monosticker.app.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID

/**
 * Stores packs as `packs.json` plus one folder of files per pack under [root].
 * Shared by the UI and the WhatsApp ContentProvider, so every mutation is synchronized.
 */
class StickerRepository(private val root: File) {

    private val json = Json { ignoreUnknownKeys = true; prettyPrint = false }
    private val indexFile = File(root, "packs.json")
    private val _packs = MutableStateFlow(load())
    val packs: StateFlow<List<StickerPack>> = _packs.asStateFlow()

    fun pack(id: String): StickerPack? = _packs.value.firstOrNull { it.id == id }

    fun packDir(packId: String): File = File(root, "packs/$packId")

    fun file(packId: String, name: String): File = File(packDir(packId), name)

    @Synchronized
    fun createPack(name: String, publisher: String, type: PackType): StickerPack {
        val pack = StickerPack(
            id = UUID.randomUUID().toString().replace("-", "").take(16),
            name = name.trim(),
            publisher = publisher.trim(),
            type = type,
        )
        packDir(pack.id).mkdirs()
        save(_packs.value + pack)
        return pack
    }

    @Synchronized
    fun deletePack(id: String) {
        packDir(id).deleteRecursively()
        save(_packs.value.filterNot { it.id == id })
    }

    /** Moves the given files into the pack folder. The tray is only taken if the pack has none yet. */
    @Synchronized
    fun addSticker(packId: String, stickerFile: File, soundFile: File?, trayCandidate: File?): Sticker {
        val pack = requireNotNull(pack(packId)) { "Unknown pack $packId" }
        val dir = packDir(packId).apply { mkdirs() }
        val stickerId = UUID.randomUUID().toString().replace("-", "").take(12)

        val stickerName = "$stickerId.webp"
        stickerFile.moveTo(File(dir, stickerName))
        val soundName = soundFile?.let { src ->
            "${stickerId}_sound.${src.extension.ifBlank { "opus" }}".also { src.moveTo(File(dir, it)) }
        }
        var trayName = pack.trayFileName
        if (trayName == null && trayCandidate != null) {
            trayName = "tray_$stickerId.${trayCandidate.extension.ifBlank { "png" }}"
            trayCandidate.moveTo(File(dir, trayName))
        } else {
            trayCandidate?.delete()
        }

        val sticker = Sticker(id = stickerId, fileName = stickerName, soundFileName = soundName)
        replace(
            pack.copy(
                stickers = pack.stickers + sticker,
                trayFileName = trayName,
                imageDataVersion = pack.imageDataVersion + 1,
            ),
        )
        return sticker
    }

    @Synchronized
    fun removeSticker(packId: String, stickerId: String) {
        val pack = pack(packId) ?: return
        val sticker = pack.stickers.firstOrNull { it.id == stickerId } ?: return
        file(packId, sticker.fileName).delete()
        sticker.soundFileName?.let { file(packId, it).delete() }
        replace(
            pack.copy(
                stickers = pack.stickers - sticker,
                imageDataVersion = pack.imageDataVersion + 1,
            ),
        )
    }

    private fun replace(updated: StickerPack) {
        save(_packs.value.map { if (it.id == updated.id) updated else it })
    }

    private fun load(): List<StickerPack> {
        if (!indexFile.exists()) return emptyList()
        return try {
            json.decodeFromString<List<StickerPack>>(indexFile.readText())
        } catch (e: SerializationException) {
            emptyList()
        } catch (e: IllegalArgumentException) {
            emptyList()
        }
    }

    private fun save(packs: List<StickerPack>) {
        root.mkdirs()
        val tmp = File(root, "packs.json.tmp")
        tmp.writeText(json.encodeToString(packs))
        if (!tmp.renameTo(indexFile)) {
            indexFile.writeText(tmp.readText())
            tmp.delete()
        }
        _packs.value = packs
    }

    private fun File.moveTo(target: File) {
        if (!renameTo(target)) {
            copyTo(target, overwrite = true)
            delete()
        }
    }
}
