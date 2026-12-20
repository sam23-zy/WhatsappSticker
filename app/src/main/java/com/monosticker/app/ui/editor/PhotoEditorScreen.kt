package com.monosticker.app.ui.editor

import android.app.Application
import android.net.Uri
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import com.monosticker.app.media.FitMode
import com.monosticker.app.media.ImageStickerMaker
import com.monosticker.app.repository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PhotoEditorUiState(val mode: FitMode = FitMode.CROP, val progress: Float? = null, val error: String? = null)

class PhotoEditorViewModel(app: Application, private val packId: String, private val uri: Uri) : AndroidViewModel(app) {
    private val _state = MutableStateFlow(PhotoEditorUiState())
    val state = _state.asStateFlow()
    private val _done = MutableStateFlow(false)
    val done = _done.asStateFlow()

    fun setMode(mode: FitMode) = _state.update { it.copy(mode = mode) }

    fun save() {
        if (_state.value.progress != null) return
        _state.update { it.copy(progress = 0.3f, error = null) }
        viewModelScope.launch {
            ImageStickerMaker(getApplication()).make(uri, _state.value.mode)
                .onSuccess { made ->
                    getApplication<Application>().repository.addSticker(packId, made.sticker, null, made.tray)
                    _done.value = true
                }
                .onFailure { e -> _state.update { it.copy(progress = null, error = e.message ?: "Couldn't make the sticker.") } }
        }
    }
}

@Composable
fun PhotoEditorScreen(packId: String, uri: Uri, onDone: () -> Unit, onBack: () -> Unit) {
    val app = LocalContext.current.applicationContext as Application
    val vm = viewModel(key = "photo:$packId:$uri") { PhotoEditorViewModel(app, packId, uri) }
    val state by vm.state.collectAsState()
    val done by vm.done.collectAsState()
    LaunchedEffect(done) { if (done) onDone() }

    PhotoEditorContent(
        mode = state.mode,
        progress = state.progress,
        error = state.error,
        preview = { modifier ->
            AsyncImage(
                model = uri,
                contentDescription = "Sticker preview",
                contentScale = if (state.mode == FitMode.CROP) ContentScale.Crop else ContentScale.Fit,
                modifier = if (state.mode == FitMode.FIT) modifier.padding(0.dp) else modifier,
            )
        },
        onModeChange = vm::setMode,
        onSave = vm::save,
        onBack = onBack,
    )
}
