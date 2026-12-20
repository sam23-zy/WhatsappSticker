package com.monosticker.app.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.monosticker.app.media.FitMode
import com.monosticker.app.ui.theme.LocalMono
import com.monosticker.app.ui.theme.Mono

/**
 * Editor shell: square preview and a control column. Stacked on phones,
 * side by side from 600 dp so landscape and tablets keep the preview large.
 */
@Composable
fun EditorScaffold(
    title: String,
    onBack: () -> Unit,
    preview: @Composable (Modifier) -> Unit,
    controls: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
        val wide = maxWidth >= 600.dp
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") }
                Text(title, style = MaterialTheme.typography.titleLarge)
            }
            if (wide) {
                Row(Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(32.dp)) {
                    Box(Modifier.weight(1f).fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                        PreviewFrame(preview, Modifier.widthIn(max = 560.dp).fillMaxWidth())
                    }
                    Column(Modifier.width(360.dp).verticalScroll(rememberScrollState())) { controls() }
                }
            } else {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
                    PreviewFrame(preview, Modifier.fillMaxWidth())
                    Spacer(Modifier.height(24.dp))
                    controls()
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    }
}

/** A 512×512 stage on a checkerboard-free hairline square, the way the sticker will be cut. */
@Composable
private fun PreviewFrame(preview: @Composable (Modifier) -> Unit, modifier: Modifier) {
    val mono = LocalMono.current
    val shape = RoundedCornerShape(24.dp)
    Box(
        modifier
            .aspectRatio(1f)
            .clip(shape)
            .background(mono.raised)
            .border(1.dp, mono.hairline, shape),
    ) {
        preview(Modifier.fillMaxSize())
    }
}

@Composable
fun SectionLabel(text: String, trailing: String? = null) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
        Text(text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        if (trailing != null) Text(trailing, style = MaterialTheme.typography.bodyMedium, color = LocalMono.current.muted)
    }
}

/** Black-and-white segmented choice used by every editor setting. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> MonoSegmented(options: List<Pair<T, String>>, selected: T, enabled: Boolean, onSelect: (T) -> Unit) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        options.forEachIndexed { i, (value, label) ->
            SegmentedButton(
                selected = selected == value,
                onClick = { onSelect(value) },
                enabled = enabled,
                shape = SegmentedButtonDefaults.itemShape(i, options.size),
                colors = SegmentedButtonDefaults.colors(
                    activeContainerColor = MaterialTheme.colorScheme.onBackground,
                    activeContentColor = MaterialTheme.colorScheme.background,
                    inactiveContainerColor = MaterialTheme.colorScheme.background,
                    disabledActiveContainerColor = LocalMono.current.hairline,
                    disabledActiveContentColor = LocalMono.current.muted,
                    disabledInactiveContainerColor = MaterialTheme.colorScheme.background,
                    disabledInactiveContentColor = LocalMono.current.muted,
                ),
                icon = {},
            ) { Text(label, maxLines = 1) }
        }
    }
}

@Composable
fun FitModePicker(mode: FitMode, enabled: Boolean, onModeChange: (FitMode) -> Unit) {
    SectionLabel("Framing")
    Spacer(Modifier.height(10.dp))
    MonoSegmented(listOf(FitMode.CROP to "Fill square", FitMode.FIT to "Show all"), mode, enabled, onModeChange)
    Spacer(Modifier.height(6.dp))
    Text(
        if (mode == FitMode.CROP) "Trims the longer side so the square is filled." else "Keeps the whole frame with transparent edges.",
        style = MaterialTheme.typography.bodyMedium,
        color = LocalMono.current.muted,
    )
}

@Composable
fun SaveSection(progress: Float?, error: String?, onSave: () -> Unit) {
    if (error != null) {
        Text(error, style = MaterialTheme.typography.bodyMedium, color = Mono.Red)
        Spacer(Modifier.height(12.dp))
    }
    if (progress != null) {
        LinearProgressIndicator(
            progress = { progress },
            color = Mono.Green,
            trackColor = LocalMono.current.raised,
            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50)),
        )
        Spacer(Modifier.height(8.dp))
        Text("Processing ${(progress * 100).toInt()}%", style = MaterialTheme.typography.bodyMedium, color = LocalMono.current.muted)
        Spacer(Modifier.height(12.dp))
    }
    Button(
        onClick = onSave,
        enabled = progress == null,
        colors = ButtonDefaults.buttonColors(
            containerColor = Mono.Green,
            contentColor = Mono.Black,
            disabledContainerColor = LocalMono.current.raised,
            disabledContentColor = LocalMono.current.muted,
        ),
        modifier = Modifier.fillMaxWidth().height(52.dp),
    ) { Text(if (progress == null) "Save sticker" else "Saving…") }
}
