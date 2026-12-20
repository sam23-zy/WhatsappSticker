package com.monosticker.app.ui.editor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.Rotate90DegreesCw
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.monosticker.app.media.EditTools
import com.monosticker.app.media.FfmpegCommands
import com.monosticker.app.media.FitMode
import com.monosticker.app.media.TextColor
import com.monosticker.app.media.TextPosition
import com.monosticker.app.media.VideoEffect
import com.monosticker.app.ui.components.SoundBadge
import com.monosticker.app.ui.theme.LocalMono
import com.monosticker.app.ui.theme.Mono
import java.util.Locale

/** Callbacks of the video editor, grouped so previews and tests can pass no-ops. */
data class VideoEditorActions(
    val onSelectClip: (Int) -> Unit = {},
    val onAddClips: () -> Unit = {},
    val onMoveClip: (Int, Int) -> Unit = { _, _ -> },
    val onRemoveClip: (Int) -> Unit = {},
    val onTrimChange: (ClosedFloatingPointRange<Float>) -> Unit = {},
    val onToolsChange: (EditTools) -> Unit = {},
    val onSoundToggle: (Boolean) -> Unit = {},
    val onModeChange: (FitMode) -> Unit = {},
    val onSave: () -> Unit = {},
    val onBack: () -> Unit = {},
)

@Composable
fun VideoEditorContent(
    state: VideoEditorUiState,
    preview: @Composable (Modifier) -> Unit,
    actions: VideoEditorActions,
    modifier: Modifier = Modifier,
) {
    val mono = LocalMono.current
    val busy = state.progress != null
    EditorScaffold("Video sticker", actions.onBack, { m -> ToolsPreview(state.tools, m, preview) }, modifier = modifier, controls = {
        Column {
            ClipStrip(state, busy, actions)
            Spacer(Modifier.height(20.dp))
            TrimSection(state, busy, actions)

            Spacer(Modifier.height(28.dp))
            ToolsSection(state.tools, busy, actions.onToolsChange)

            Spacer(Modifier.height(28.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                SoundBadge(size = 32.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Sound", style = MaterialTheme.typography.titleMedium)
                    Text(
                        when {
                            state.clips.isNotEmpty() && !state.hasAudio -> "These clips have no sound."
                            state.withSound -> "Plays when the sticker is tapped in WhatsApp."
                            else -> "The sticker will move without sound."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = mono.muted,
                    )
                }
                Switch(
                    checked = state.hasAudio && state.withSound,
                    onCheckedChange = actions.onSoundToggle,
                    enabled = state.hasAudio && !busy,
                    colors = SwitchDefaults.colors(
                        checkedTrackColor = Mono.Yellow,
                        checkedThumbColor = Mono.Black,
                        checkedBorderColor = Mono.Yellow,
                    ),
                )
            }

            Spacer(Modifier.height(28.dp))
            FitModePicker(state.mode, enabled = !busy, onModeChange = actions.onModeChange)

            Spacer(Modifier.height(28.dp))
            SaveSection(state.progress, state.error, actions.onSave)
        }
    })
}

@Composable
private fun ClipStrip(state: VideoEditorUiState, busy: Boolean, actions: VideoEditorActions) {
    val mono = LocalMono.current
    SectionLabel("Clips", "${state.clips.size} of ${VideoEditorUiState.MAX_CLIPS}")
    Spacer(Modifier.height(10.dp))
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        state.clips.forEachIndexed { i, clip ->
            val selected = i == state.selected
            val shape = RoundedCornerShape(14.dp)
            Box(
                Modifier
                    .size(76.dp)
                    .clip(shape)
                    .background(mono.raised)
                    .border(if (selected) 3.dp else 1.dp, if (selected) MaterialTheme.colorScheme.onBackground else mono.hairline, shape)
                    .clickable(enabled = !busy) { actions.onSelectClip(i) },
            ) {
                AsyncImage(
                    model = clip.uri,
                    contentDescription = "Clip ${i + 1}",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().padding(if (selected) 3.dp else 1.dp).clip(RoundedCornerShape(11.dp)),
                )
                Text(
                    "${i + 1}",
                    style = MaterialTheme.typography.labelMedium,
                    color = Mono.Black,
                    modifier = Modifier.padding(6.dp).background(Mono.White, CircleShape).padding(horizontal = 7.dp, vertical = 1.dp),
                )
                Text(
                    seconds(clip.lengthMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = Mono.White,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp)
                        .background(Mono.Black.copy(alpha = 0.7f), RoundedCornerShape(6.dp)).padding(horizontal = 5.dp, vertical = 1.dp),
                )
            }
        }
        if (state.canAddClip) {
            val shape = RoundedCornerShape(14.dp)
            Column(
                Modifier
                    .size(76.dp)
                    .clip(shape)
                    .border(1.dp, mono.hairline, shape)
                    .clickable(enabled = !busy, onClick = actions.onAddClips),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null)
                Text("Add clip", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
    if (state.clips.size > 1) {
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Clip ${state.selected + 1}",
                style = MaterialTheme.typography.bodyMedium,
                color = mono.muted,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = { actions.onMoveClip(state.selected, -1) }, enabled = !busy && state.selected > 0) {
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Move clip earlier")
            }
            IconButton(onClick = { actions.onMoveClip(state.selected, 1) }, enabled = !busy && state.selected < state.clips.lastIndex) {
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Move clip later")
            }
            IconButton(onClick = { actions.onRemoveClip(state.selected) }, enabled = !busy) {
                Icon(Icons.Rounded.Close, contentDescription = "Remove clip", tint = Mono.Red)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TrimSection(state: VideoEditorUiState, busy: Boolean, actions: VideoEditorActions) {
    val mono = LocalMono.current
    val clip = state.current
    SectionLabel("Cut", clip?.let { "${clock(it.startMs)} to ${clock(it.endMs)}" })
    Spacer(Modifier.height(4.dp))
    RangeSlider(
        value = (clip?.startMs ?: 0L).toFloat()..(clip?.endMs ?: 0L).toFloat(),
        onValueChange = actions.onTrimChange,
        valueRange = 0f..(clip?.durationMs ?: 1L).coerceAtLeast(1).toFloat(),
        enabled = !busy && clip != null,
        colors = SliderDefaults.colors(
            thumbColor = MaterialTheme.colorScheme.onBackground,
            activeTrackColor = MaterialTheme.colorScheme.onBackground,
            inactiveTrackColor = mono.hairline,
        ),
    )
    val max = FfmpegCommands.MAX_DURATION_MS
    LengthMeter(state.outputMs.toFloat() / max)
    Spacer(Modifier.height(6.dp))
    Text(
        "Sticker length ${seconds(state.outputMs)} of ${max / 1000} s" +
            if (state.tools.boomerang) ", boomerang included." else ".",
        style = MaterialTheme.typography.bodyMedium,
        color = mono.muted,
    )
}

/** Thin bar showing how much of WhatsApp's 10 seconds is used. */
@Composable
private fun LengthMeter(fraction: Float) {
    val mono = LocalMono.current
    Box(Modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(mono.hairline)) {
        Box(
            Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).height(4.dp).clip(CircleShape)
                .background(if (fraction >= 0.999f) Mono.Yellow else Mono.Green),
        )
    }
}

@Composable
private fun ToolsSection(tools: EditTools, busy: Boolean, onChange: (EditTools) -> Unit) {
    val mono = LocalMono.current
    SectionLabel("Tools")
    Spacer(Modifier.height(14.dp))

    ToolLabel("Speed")
    MonoSegmented(EditTools.SPEEDS.map { it to speedLabel(it) }, tools.speed, !busy) { onChange(tools.copy(speed = it)) }

    Spacer(Modifier.height(16.dp))
    ToolLabel("Look")
    MonoSegmented(
        listOf(VideoEffect.NONE to "Normal", VideoEffect.MONO to "Mono", VideoEffect.VIVID to "Vivid"),
        tools.effect, !busy,
    ) { onChange(tools.copy(effect = it)) }

    Spacer(Modifier.height(16.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        ToolButton(
            "Rotate", tools.rotation != 0, !busy, Modifier.weight(1f),
            icon = { Icon(Icons.Rounded.Rotate90DegreesCw, contentDescription = null, Modifier.size(18.dp)) },
        ) { onChange(tools.copy(rotation = (tools.rotation + 90) % 360)) }
        ToolButton(
            "Mirror", tools.flip, !busy, Modifier.weight(1f),
            icon = { Icon(Icons.Rounded.Flip, contentDescription = null, Modifier.size(18.dp)) },
        ) { onChange(tools.copy(flip = !tools.flip)) }
    }

    Spacer(Modifier.height(16.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Boomerang", style = MaterialTheme.typography.titleSmall)
            Text("Plays forward, then backward.", style = MaterialTheme.typography.bodyMedium, color = mono.muted)
        }
        Switch(
            checked = tools.boomerang,
            onCheckedChange = { onChange(tools.copy(boomerang = it)) },
            enabled = !busy,
            colors = SwitchDefaults.colors(
                checkedTrackColor = MaterialTheme.colorScheme.onBackground,
                checkedThumbColor = MaterialTheme.colorScheme.background,
                checkedBorderColor = MaterialTheme.colorScheme.onBackground,
            ),
        )
    }

    Spacer(Modifier.height(16.dp))
    ToolLabel("Caption")
    OutlinedTextField(
        value = tools.text,
        onValueChange = { onChange(tools.copy(text = EditTools.cleanCaption(it))) },
        enabled = !busy,
        singleLine = true,
        placeholder = { Text("Add text to the sticker") },
        supportingText = { Text("${tools.text.length} / ${EditTools.MAX_TEXT} · Letters and numbers, no emoji") },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MaterialTheme.colorScheme.onBackground,
            unfocusedBorderColor = mono.hairline,
            cursorColor = MaterialTheme.colorScheme.onBackground,
        ),
        modifier = Modifier.fillMaxWidth(),
    )
    if (tools.text.isNotBlank()) {
        Spacer(Modifier.height(4.dp))
        MonoSegmented(listOf(TextPosition.TOP to "Top", TextPosition.BOTTOM to "Bottom"), tools.textPosition, !busy) {
            onChange(tools.copy(textPosition = it))
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            TextColor.entries.forEach { c ->
                ColorDot(Color(c.fill), Color(c.border), selected = c == tools.textColor, enabled = !busy) {
                    onChange(tools.copy(textColor = c))
                }
            }
        }
    }
}

@Composable
private fun ToolLabel(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall)
    Spacer(Modifier.height(8.dp))
}

@Composable
private fun ToolButton(
    label: String,
    active: Boolean,
    enabled: Boolean,
    modifier: Modifier,
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
) {
    val ink = MaterialTheme.colorScheme.onBackground
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        border = BorderStroke(if (active) 2.dp else 1.dp, if (active) ink else LocalMono.current.hairline),
        modifier = modifier,
    ) {
        icon()
        Spacer(Modifier.width(8.dp))
        Text(label, color = ink)
    }
}

@Composable
private fun ColorDot(fill: Color, ring: Color, selected: Boolean, enabled: Boolean, size: Dp = 36.dp, onClick: () -> Unit) {
    Box(
        Modifier
            .size(size)
            .clip(CircleShape)
            .background(fill)
            .border(if (selected) 3.dp else 1.dp, if (selected) Mono.Green else LocalMono.current.hairline, CircleShape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = ring, modifier = Modifier.size(18.dp))
    }
}

private fun speedLabel(speed: Float): String =
    if (speed % 1f == 0f) "${speed.toInt()}×" else "${speed}×"

private fun clock(ms: Long): String = String.format(Locale.US, "%d:%02d", ms / 60_000, (ms / 1000) % 60)

private fun seconds(ms: Long): String = String.format(Locale.US, "%.1f s", ms / 1000.0)
