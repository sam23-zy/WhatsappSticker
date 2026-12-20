package com.monosticker.app.ui.editor

import org.junit.Assert.assertEquals
import org.junit.Test

class VideoEditorUiStateTest {

    private val base = VideoEditorUiState(durationMs = 30_000, startMs = 0, endMs = 10_000, hasAudio = true)

    @Test
    fun draggingEndPastTenSeconds_pullsStartAlong() {
        val s = base.withTrim(0f, 14_000f)
        assertEquals(4_000L, s.startMs)
        assertEquals(14_000L, s.endMs)
    }

    @Test
    fun draggingStartBackPastTenSeconds_pullsEndAlong() {
        val s = base.copy(startMs = 12_000, endMs = 20_000).withTrim(5_000f, 20_000f)
        assertEquals(5_000L, s.startMs)
        assertEquals(15_000L, s.endMs)
    }

    @Test
    fun rangeInsideLimit_isKept() {
        val s = base.withTrim(2_000f, 6_500f)
        assertEquals(2_000L, s.startMs)
        assertEquals(6_500L, s.endMs)
    }

    @Test
    fun thumbsNeverCrossBelowHalfSecond() {
        val s = base.withTrim(5_000f, 5_100f)
        assertEquals(500L, s.endMs - s.startMs)
    }
}
