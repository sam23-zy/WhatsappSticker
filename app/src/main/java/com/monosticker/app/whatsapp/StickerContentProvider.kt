package com.monosticker.app.whatsapp

import android.content.ContentProvider
import android.content.ContentValues
import android.content.UriMatcher
import android.content.res.AssetFileDescriptor
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.monosticker.app.MonoStickerApp
import com.monosticker.app.data.PackType
import com.monosticker.app.data.StickerPack
import com.monosticker.app.data.StickerRepository
import java.io.FileNotFoundException

/**
 * The contract WhatsApp reads sticker packs through (see WhatsApp/stickers Android README),
 * including the optional `sticker_sound_file_name` column for sound stickers.
 */
class StickerContentProvider : ContentProvider() {

    companion object {
        const val PACK_IDENTIFIER = "sticker_pack_identifier"
        const val PACK_NAME = "sticker_pack_name"
        const val PACK_PUBLISHER = "sticker_pack_publisher"
        const val PACK_ICON = "sticker_pack_icon"
        const val ANDROID_STORE_LINK = "android_play_store_link"
        const val IOS_STORE_LINK = "ios_app_download_link"
        const val PUBLISHER_EMAIL = "sticker_pack_publisher_email"
        const val PUBLISHER_WEBSITE = "sticker_pack_publisher_website"
        const val PRIVACY_POLICY = "sticker_pack_privacy_policy_website"
        const val LICENSE_AGREEMENT = "sticker_pack_license_agreement_website"
        const val IMAGE_DATA_VERSION = "image_data_version"
        const val AVOID_CACHE = "whatsapp_will_not_cache_stickers"
        const val ANIMATED_PACK = "animated_sticker_pack"

        const val STICKER_FILE_NAME = "sticker_file_name"
        const val STICKER_EMOJI = "sticker_emoji"
        const val STICKER_ACCESSIBILITY_TEXT = "sticker_accessibility_text"
        const val STICKER_SOUND_FILE_NAME = "sticker_sound_file_name"

        /** WhatsApp's limit for static stickers (animated allow 255); the stricter one fits both. */
        const val MAX_ACCESSIBILITY_TEXT = 125

        private const val METADATA = "metadata"
        private const val STICKERS = "stickers"
        private const val STICKERS_ASSET = "stickers_asset"

        private const val CODE_ALL_METADATA = 1
        private const val CODE_ONE_METADATA = 2
        private const val CODE_STICKERS = 3
        private const val CODE_ASSET = 4

        private val METADATA_COLUMNS = arrayOf(
            PACK_IDENTIFIER, PACK_NAME, PACK_PUBLISHER, PACK_ICON, ANDROID_STORE_LINK, IOS_STORE_LINK,
            PUBLISHER_EMAIL, PUBLISHER_WEBSITE, PRIVACY_POLICY, LICENSE_AGREEMENT, IMAGE_DATA_VERSION,
            AVOID_CACHE, ANIMATED_PACK,
        )
        private val STICKER_COLUMNS = arrayOf(
            STICKER_FILE_NAME, STICKER_EMOJI, STICKER_ACCESSIBILITY_TEXT, STICKER_SOUND_FILE_NAME,
        )
    }

    private val matcher = UriMatcher(UriMatcher.NO_MATCH)

    private val repository: StickerRepository
        get() = (context!!.applicationContext as MonoStickerApp).repository

    override fun onCreate(): Boolean {
        val authority = requireNotNull(context).packageName + ".stickercontentprovider"
        matcher.addURI(authority, METADATA, CODE_ALL_METADATA)
        matcher.addURI(authority, "$METADATA/*", CODE_ONE_METADATA)
        matcher.addURI(authority, "$STICKERS/*", CODE_STICKERS)
        matcher.addURI(authority, "$STICKERS_ASSET/*/*", CODE_ASSET)
        return true
    }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor = when (matcher.match(uri)) {
        CODE_ALL_METADATA -> metadataCursor(repository.packs.value)
        CODE_ONE_METADATA -> metadataCursor(listOfNotNull(repository.pack(uri.lastPathSegment.orEmpty())))
        CODE_STICKERS -> stickersCursor(repository.pack(uri.lastPathSegment.orEmpty()))
        else -> throw IllegalArgumentException("Unknown URI: $uri")
    }.apply { setNotificationUri(context!!.contentResolver, uri) }

    private fun metadataCursor(packs: List<StickerPack>): Cursor {
        val cursor = MatrixCursor(METADATA_COLUMNS)
        for (pack in packs) {
            cursor.addRow(
                arrayOf<Any?>(
                    pack.id, pack.name, pack.publisher, pack.trayFileName.orEmpty(), "", "", "", "", "", "",
                    pack.imageDataVersion.toString(), 0, if (pack.type == PackType.ANIMATED) 1 else 0,
                ),
            )
        }
        return cursor
    }

    private fun stickersCursor(pack: StickerPack?): Cursor {
        val cursor = MatrixCursor(STICKER_COLUMNS)
        pack?.stickers?.forEach { s ->
            cursor.addRow(
                arrayOf<Any?>(s.fileName, s.emojis.joinToString(","), "Sticker from ${pack.name}".take(MAX_ACCESSIBILITY_TEXT), s.soundFileName),
            )
        }
        return cursor
    }

    override fun openAssetFile(uri: Uri, mode: String): AssetFileDescriptor? {
        if (matcher.match(uri) != CODE_ASSET) throw IllegalArgumentException("Unknown URI: $uri")
        val segments = uri.pathSegments
        val packId = segments[segments.size - 2]
        val name = segments.last()
        val pack = repository.pack(packId) ?: throw FileNotFoundException(uri.toString())
        val known = name == pack.trayFileName ||
            pack.stickers.any { it.fileName == name || it.soundFileName == name }
        if (!known) throw FileNotFoundException(uri.toString())
        val file = repository.file(packId, name)
        val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
        return AssetFileDescriptor(pfd, 0, file.length())
    }

    override fun getType(uri: Uri): String? = when (matcher.match(uri)) {
        CODE_ALL_METADATA -> "vnd.android.cursor.dir/vnd.${context!!.packageName}.metadata"
        CODE_ONE_METADATA -> "vnd.android.cursor.item/vnd.${context!!.packageName}.metadata"
        CODE_STICKERS -> "vnd.android.cursor.dir/vnd.${context!!.packageName}.stickers"
        CODE_ASSET -> when {
            uri.lastPathSegment.orEmpty().endsWith(".webp") -> "image/webp"
            uri.lastPathSegment.orEmpty().endsWith(".png") -> "image/png"
            uri.lastPathSegment.orEmpty().endsWith(".opus") -> "audio/ogg"
            uri.lastPathSegment.orEmpty().endsWith(".m4a") -> "audio/mp4"
            else -> "application/octet-stream"
        }
        else -> null
    }

    override fun insert(uri: Uri, values: ContentValues?): Uri = throw UnsupportedOperationException()
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int =
        throw UnsupportedOperationException()
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int =
        throw UnsupportedOperationException()
}
