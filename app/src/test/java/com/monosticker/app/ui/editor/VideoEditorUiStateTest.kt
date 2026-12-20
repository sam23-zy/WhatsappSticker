package com.monosticker.app.ui.editor

import com.monosticker.app.media.EditTools
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoEditorUiStateTest {

    private fun clip(len: Long, dur: Long = 30_000, start: Long = 0) =
        ClipUi(uri = "u$len$start", durationMs = dur, startMs = start, endMs = start + len, hasAudio = true)

    private val one = VideoEditorUiState(clips = listOf(clip(10_000)))

    @Test
    fun draggingEndPastTenSeconds_pullsStartAlong() {
        val s = one.withTrim(0f, 14_000f).clips[0]
        assertEquals(4_000L, s.startMs)
        assertEquals(14_000L, s.endMs)
    }

    @Test
    fun draggingStartBackPastTenSeconds_pullsEndAlong() {
        val s = VideoEditorUiState(clips = listOf(clip(8_000, start = 12_000))).withTrim(5_000f, 20_000f).clips[0]
        assertEquals(5_000L, s.startMs)
        assertEquals(15_000L, s.endMs)
    }

    @Test
    fun rangeInsideLimit_isKept() {
        val s = one.withTrim(2_000f, 6_500f).clips[0]
        assertEquals(2_000L to 6_500L, s.startMs to s.endMs)
    }

    @Test
    fun thumbsNeverCrossBelowHalfSecond() {
        val s = one.withTrim(5_000f, 5_100f).clips[0]
        assertEquals(500L, s.endMs - s.startMs)
    }

    @Test
    fun secondClip_onlyGetsWhatIsLeftOfTheTenSeconds() {
        val s = VideoEditorUiState(clips = listOf(clip(6_000), clip(1_000)), selected = 1).withTrim(0f, 9_000f)
        assertEquals(4_000L, s.clips[1].endMs - s.clips[1].startMs)
        assertEquals(10_000L, s.outputMs)
    }

    @Test
    fun boomerang_halvesTheSourceBudget() {
        val s = one.withTools(EditTools(boomerang = true))
        assertEquals(5_000L, s.sourceMs)
        assertEquals(10_000L, s.outputMs)
    }

    @Test
    fun doubleSpeed_allowsTwentySecondsOfSource() {
        val s = VideoEditorUiState(clips = listOf(clip(20_000))).withTools(EditTools(speed = 2f))
        assertEquals(20_000L, s.sourceMs)
        assertEquals(10_000L, s.outputMs)
    }

    @Test
    fun slowingDown_sharesTheCutAcrossClips() {
        val s = VideoEditorUiState(clips = listOf(clip(4_000), clip(4_000))).withTools(EditTools(speed = 0.5f))
        assertEquals(2_500L, s.clips[0].lengthMs)
        assertEquals(2_500L, s.clips[1].lengthMs)
    }

    @Test
    fun addClips_capsAtFiveAndFitsBudget() {
        val s = one.addClips((1..7).map { clip(3_000) })
        assertEquals(5, s.clips.size)
        assertTrue(s.outputMs <= 10_000L)
        assertTrue(s.clips.all { it.lengthMs >= 500L })
    }

    @Test
    fun moveClip_reordersAndKeepsSelection() {
        val a = clip(1_000); val b = clip(2_000)
        val s = VideoEditorUiState(clips = listOf(a, b), selected = 1).moveClip(1, -1)
        assertEquals(listOf(b, a), s.clips)
        assertEquals(0, s.selected)
    }

    @Test
    fun removeClip_keepsAtLeastOne() {
        val s = one.removeClip(0)
        assertEquals(1, s.clips.size)
    }

    @Test
    fun shareCut_leavesShortClipsWhole() {
        val s = VideoEditorUiState(clips = listOf(clip(1_000), clip(8_000), clip(8_000)))
            .withTools(EditTools())
        assertEquals(listOf(1_000L, 4_500L, 4_500L), s.clips.map { it.lengthMs })
    }
}
