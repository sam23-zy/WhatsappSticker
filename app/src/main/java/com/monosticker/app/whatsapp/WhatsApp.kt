package com.monosticker.app.whatsapp

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri

/** Talking to the WhatsApp apps: the add-pack intent and the "already added" check. */
object WhatsApp {
    const val ACTION_ENABLE_STICKER_PACK = "com.whatsapp.intent.action.ENABLE_STICKER_PACK"
    private const val CONSUMER = "com.whatsapp"
    private const val BUSINESS = "com.whatsapp.w4b"

    fun authority(context: Context) = context.packageName + ".stickercontentprovider"

    fun addPackIntent(context: Context, packId: String, packName: String): Intent =
        Intent(ACTION_ENABLE_STICKER_PACK).apply {
            putExtra("sticker_pack_id", packId)
            putExtra("sticker_pack_authority", authority(context))
            putExtra("sticker_pack_name", packName)
        }

    fun isInstalled(context: Context): Boolean = installed(context, CONSUMER) || installed(context, BUSINESS)

    /** True when every installed WhatsApp already lists this pack. */
    fun isPackAdded(context: Context, packId: String): Boolean {
        val apps = listOf(CONSUMER, BUSINESS).filter { installed(context, it) }
        if (apps.isEmpty()) return false
        return apps.all { whitelisted(context, it, packId) }
    }

    private fun installed(context: Context, pkg: String): Boolean = try {
        context.packageManager.getPackageInfo(pkg, 0)
        true
    } catch (e: PackageManager.NameNotFoundException) {
        false
    }

    private fun whitelisted(context: Context, pkg: String, packId: String): Boolean = try {
        val uri = Uri.Builder().scheme("content").authority("$pkg.provider.sticker_whitelist_check")
            .appendPath("is_whitelisted")
            .appendQueryParameter("authority", authority(context))
            .appendQueryParameter("identifier", packId)
            .build()
        context.contentResolver.query(uri, null, null, null, null)?.use { c ->
            c.moveToFirst() && c.getInt(c.getColumnIndexOrThrow("result")) == 1
        } ?: false
    } catch (e: Exception) {
        false
    }
}
