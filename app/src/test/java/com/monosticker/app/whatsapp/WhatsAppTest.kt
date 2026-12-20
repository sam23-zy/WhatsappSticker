package com.monosticker.app.whatsapp

import android.content.Context
import android.content.pm.PackageInfo
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class WhatsAppTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun addPackIntent_carriesPackIdAuthorityAndName() {
        val intent = WhatsApp.addPackIntent(context, "abc", "Kucing")

        assertEquals("com.whatsapp.intent.action.ENABLE_STICKER_PACK", intent.action)
        assertEquals("abc", intent.getStringExtra("sticker_pack_id"))
        assertEquals("com.monosticker.app.stickercontentprovider", intent.getStringExtra("sticker_pack_authority"))
        assertEquals("Kucing", intent.getStringExtra("sticker_pack_name"))
    }

    @Test
    fun noWhatsApp_isReportedNotInstalled() {
        assertFalse(WhatsApp.isInstalled(context))
    }

    @Test
    fun consumerWhatsApp_isDetected() {
        shadowOf(context.packageManager).installPackage(PackageInfo().apply { packageName = "com.whatsapp" })

        assertTrue(WhatsApp.isInstalled(context))
    }
}
