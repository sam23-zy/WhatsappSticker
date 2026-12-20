package com.monosticker.app.media

import org.junit.Assert.assertEquals
import org.junit.Test

class EditToolsTest {

    @Test
    fun cleanCaption_dropsEmojiAndNewlines() {
        assertEquals("bruh  ok", EditTools.cleanCaption("bruh 😭 ok"))
        assertEquals("a b", EditTools.cleanCaption("a\nb"))
        assertEquals("Love it", EditTools.cleanCaption("Love it❤️"))
    }

    @Test
    fun cleanCaption_keepsAccentsAndPunctuationAndCaps() {
        assertEquals("Café 100%!", EditTools.cleanCaption("Café 100%!"))
        assertEquals(EditTools.MAX_TEXT, EditTools.cleanCaption("x".repeat(99)).length)
    }

    @Test
    fun budget_followsSpeedAndBoomerang() {
        assertEquals(20_000L, EditTools(speed = 2f).sourceBudgetMs(10_000))
        assertEquals(2_500L, EditTools(speed = 0.5f, boomerang = true).sourceBudgetMs(10_000))
        assertEquals(10_000L, EditTools(speed = 0.5f, boomerang = true).outputMs(2_500))
    }
}
