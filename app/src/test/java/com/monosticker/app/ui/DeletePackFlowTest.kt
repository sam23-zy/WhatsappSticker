package com.monosticker.app.ui

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.monosticker.app.MainActivity
import com.monosticker.app.data.PackType
import com.monosticker.app.repository
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DeletePackFlowTest {

    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    @Test
    fun deletingPack_returnsToHome() {
        rule.runOnUiThread { rule.activity.repository.createPack("Hapus saya", "Saya", PackType.STATIC) }
        rule.onNodeWithText("Hapus saya").performClick()
        rule.onNodeWithContentDescription("Menu paket").performClick()
        rule.onNodeWithText("Hapus paket").performClick()
        rule.onNodeWithText("Hapus paket").performClick()
        rule.waitForIdle()

        rule.onNodeWithText("Belum ada paket").assertExists()
    }
}
