package com.monosticker.app.ui.editor

import com.monosticker.app.media.EditTools
import com.monosticker.app.media.FfmpegCommands
import com.monosticker.app.media.FitMode

/** One picked video and the part of it that goes into the sticker. */
data class ClipUi(
    val uri: String,
    val durationMs: Long,
    val startMs: Long,
    val endMs: Long,
    val hasAudio: Boolean,
) {
    val lengthMs: Long get() = endMs - startMs
}

data class VideoEditorUiState(
    val clips: List<ClipUi> = emptyList(),
    val selected: Int = 0,
    val withSound: Boolean = true,
    val mode: FitMode = FitMode.CROP,
    val tools: EditTools = EditTools(),
    /** Non-null while converting, 0f..1f. */
    val progress: Float? = null,
    val error: String? = null,
) {
    val current: ClipUi? get() = clips.getOrNull(selected)
    val hasAudio: Boolean get() = clips.any { it.hasAudio }

    /** Source video used, summed over the clips. */
    val sourceMs: Long get() = clips.sumOf { it.lengthMs }

    /** Length of the finished sticker after speed and boomerang. */
    val outputMs: Long get() = tools.outputMs(sourceMs)

    /** How much source fits in WhatsApp's 10 seconds with the current speed and boomerang. */
    val sourceBudgetMs: Long get() = tools.sourceBudgetMs(FfmpegCommands.MAX_DURATION_MS)

    val canAddClip: Boolean get() = clips.size < MAX_CLIPS

    /**
     * Applies a slider drag on the selected clip, keeping it at least 0.5 s and the whole
     * sticker within budget: the thumb being dragged wins and the other one is pulled along.
     */
    fun withTrim(start: Float, end: Float): VideoEditorUiState {
        val clip = current ?: return this
        val min = FfmpegCommands.MIN_DURATION_MS
        val others = sourceMs - clip.lengthMs
        val max = (sourceBudgetMs - others).coerceAtLeast(min)
        var s = start.toLong().coerceIn(0, clip.durationMs)
        var e = end.toLong().coerceIn(s, clip.durationMs)
        val startMoved = s != clip.startMs
        if (e - s > max) {
            if (startMoved && e == clip.endMs) e = s + max else s = e - max
        }
        if (e - s < min) {
            e = minOf(clip.durationMs, s + min)
            s = maxOf(0, e - min)
        }
        return replace(selected, clip.copy(startMs = s, endMs = e))
    }

    fun withTools(tools: EditTools): VideoEditorUiState = copy(tools = tools).fitToBudget()

    fun addClips(added: List<ClipUi>): VideoEditorUiState =
        copy(clips = (clips + added).take(MAX_CLIPS)).fitToBudget()

    fun removeClip(index: Int): VideoEditorUiState {
        if (clips.size <= 1 || index !in clips.indices) return this
        val next = clips.toMutableList().apply { removeAt(index) }
        val sel = when {
            selected > index -> selected - 1
            selected == index -> index.coerceAtMost(next.lastIndex)
            else -> selected
        }
        return copy(clips = next, selected = sel)
    }

    /** Moves clip [index] by [delta] places; the selection follows it. */
    fun moveClip(index: Int, delta: Int): VideoEditorUiState {
        val to = index + delta
        if (index !in clips.indices || to !in clips.indices) return this
        val next = clips.toMutableList().apply { add(to, removeAt(index)) }
        val sel = when (selected) {
            index -> to
            to -> index
            else -> selected
        }
        return copy(clips = next, selected = sel)
    }

    /**
     * Shortens clips until the sticker fits: every clip gets an equal share of the budget,
     * and clips shorter than their share keep their whole cut (water filling).
     */
    fun fitToBudget(): VideoEditorUiState {
        val budget = sourceBudgetMs
        if (sourceMs <= budget || clips.isEmpty()) return this
        val lengths = clips.map { it.lengthMs }.sorted()
        var left = budget
        var cap = budget
        for ((i, len) in lengths.withIndex()) {
            val share = left / (lengths.size - i)
            if (len >= share) {
                cap = share
                break
            }
            left -= len
        }
        val cut = cap.coerceAtLeast(FfmpegCommands.MIN_DURATION_MS)
        return copy(clips = clips.map { if (it.lengthMs > cut) it.copy(endMs = it.startMs + cut) else it })
    }

    private fun replace(index: Int, clip: ClipUi) =
        copy(clips = clips.toMutableList().apply { set(index, clip) })

    companion object {
        const val MAX_CLIPS = 5
    }
}
