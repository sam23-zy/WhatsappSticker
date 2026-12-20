package com.monosticker.app.ui.editor

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.monosticker.app.media.FfmpegCommands
import com.monosticker.app.media.FitMode
import com.monosticker.app.ui.components.SoundBadge
import com.monosticker.app.ui.theme.LocalMono
import com.monosticker.app.ui.theme.Mono
import java.util.Locale

data class VideoEditorUiState(
    val durationMs: Long = 0,
    val startMs: Long = 0,
    val endMs: Long = 0,
    val hasAudio: Boolean = false,
    val withSound: Boolean = true,
    val mode: FitMode = FitMode.CROP,
    /** Non-null while converting, 0f..1f. */
    val progress: Float? = null,
    val error: String? = null,
) {
    /**
     * Applies a slider drag while keeping the cut between 0.5 and 10 seconds: the thumb the
     * person is dragging wins, and the other one is pulled along.
     */
    fun withTrim(start: Float, end: Float): VideoEditorUiState {
        var s = start.toLong().coerceIn(0, durationMs)
        var e = end.toLong().coerceIn(s, durationMs)
        val startMoved = s != startMs
        val max = FfmpegCommands.MAX_DURATION_MS
        val min = FfmpegCommands.MIN_DURATION_MS
        if (e - s > max) {
            if (startMoved && e == endMs) e = s + max else s = e - max
        }
        if (e - s < min) {
            e = minOf(durationMs, s + min)
            s = maxOf(0, e - min)
        }
        return copy(startMs = s, endMs = e)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoEditorContent(
    state: VideoEditorUiState,
    preview: @Composable (Modifier) -> Unit,
    onTrimChange: (ClosedFloatingPointRange<Float>) -> Unit,
    onSoundToggle: (Boolean) -> Unit,
    onModeChange: (FitMode) -> Unit,
    onSave: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val mono = LocalMono.current
    val busy = state.progress != null
    EditorScaffold("Stiker video", onBack, preview, modifier = modifier, controls = {
        Column {
            val len = state.endMs - state.startMs
            SectionLabel("Potongan", "${clock(state.startMs)} sampai ${clock(state.endMs)}")
            Spacer(Modifier.height(4.dp))
            RangeSlider(
                value = state.startMs.toFloat()..state.endMs.toFloat(),
                onValueChange = onTrimChange,
                valueRange = 0f..state.durationMs.coerceAtLeast(1).toFloat(),
                enabled = !busy && state.durationMs > 0,
                colors = SliderDefaults.colors(
                    thumbColor = MaterialTheme.colorScheme.onBackground,
                    activeTrackColor = MaterialTheme.colorScheme.onBackground,
                    inactiveTrackColor = mono.hairline,
                ),
            )
            Text(
                "${seconds(len)} dipakai. WhatsApp membatasi stiker maksimal ${FfmpegCommands.MAX_DURATION_MS / 1000} detik.",
                style = MaterialTheme.typography.bodyMedium,
                color = mono.muted,
            )

            Spacer(Modifier.height(28.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                SoundBadge(size = 32.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Suara", style = MaterialTheme.typography.titleMedium)
                    Text(
                        when {
                            !state.hasAudio -> "Video ini tidak punya suara."
                            state.withSound -> "Diputar saat stiker diketuk di WhatsApp."
                            else -> "Stiker akan bergerak tanpa suara."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = mono.muted,
                    )
                }
                Switch(
                    checked = state.hasAudio && state.withSound,
                    onCheckedChange = onSoundToggle,
                    enabled = state.hasAudio && !busy,
                    colors = SwitchDefaults.colors(
                        checkedTrackColor = Mono.Yellow,
                        checkedThumbColor = Mono.Black,
                        checkedBorderColor = Mono.Yellow,
                    ),
                )
            }

            Spacer(Modifier.height(28.dp))
            FitModePicker(state.mode, enabled = !busy, onModeChange = onModeChange)

            Spacer(Modifier.height(28.dp))
            SaveSection(state.progress, state.error, onSave)
        }
    })
}

private fun clock(ms: Long): String = String.format(Locale.US, "%d:%02d", ms / 60_000, (ms / 1000) % 60)

private fun seconds(ms: Long): String = String.format(Locale("id"), "%.1f detik", ms / 1000.0)
