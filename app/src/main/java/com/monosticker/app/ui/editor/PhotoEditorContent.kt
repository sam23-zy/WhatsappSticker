package com.monosticker.app.ui.editor

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.monosticker.app.media.FitMode

@Composable
fun PhotoEditorContent(
    mode: FitMode,
    progress: Float?,
    error: String?,
    preview: @Composable (Modifier) -> Unit,
    onModeChange: (FitMode) -> Unit,
    onSave: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    EditorScaffold("Photo sticker", onBack, preview, modifier = modifier, controls = {
        Column {
            FitModePicker(mode, enabled = progress == null, onModeChange = onModeChange)
            Spacer(Modifier.height(28.dp))
            SaveSection(progress, error, onSave)
        }
    })
}
