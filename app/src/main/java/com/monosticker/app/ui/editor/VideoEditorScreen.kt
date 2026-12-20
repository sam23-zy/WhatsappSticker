package com.monosticker.app.ui.editor

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.compose.ContentFrame
import com.monosticker.app.media.FitMode
import com.monosticker.app.media.VideoStickerMaker
import com.monosticker.app.repository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class VideoEditorViewModel(app: Application, private val packId: String, private val uri: Uri) : AndroidViewModel(app) {

    private val maker = VideoStickerMaker(app)
    val player: ExoPlayer = ExoPlayer.Builder(app).build().apply {
        setMediaItem(MediaItem.fromUri(uri))
        repeatMode = Player.REPEAT_MODE_OFF
        prepare()
        playWhenReady = true
    }

    private val _state = MutableStateFlow(VideoEditorUiState())
    val state = _state.asStateFlow()
    private val _done = MutableStateFlow(false)
    val done = _done.asStateFlow()

    init {
        viewModelScope.launch {
            val info = runCatching { maker.probe(uri) }.getOrNull()
            var duration = info?.durationMs ?: 0L
            while (duration <= 0L) {
                delay(100)
                duration = player.duration.takeIf { it > 0 } ?: 0L
            }
            _state.update {
                it.copy(durationMs = duration, hasAudio = info?.hasAudio ?: true).withTrim(0f, duration.toFloat())
            }
        }
        // Loop the preview inside the chosen cut, so what you hear is what the sticker gets.
        viewModelScope.launch {
            while (true) {
                delay(80)
                val s = _state.value
                if (s.endMs > 0 && (player.currentPosition >= s.endMs || player.currentPosition < s.startMs - 250)) {
                    player.seekTo(s.startMs)
                    player.play()
                }
            }
        }
    }

    fun setTrim(range: ClosedFloatingPointRange<Float>) {
        val before = _state.value
        val after = before.withTrim(range.start, range.endInclusive)
        _state.value = after.copy(error = null)
        player.seekTo(if (after.startMs != before.startMs) after.startMs else maxOf(after.startMs, after.endMs - 1500))
    }

    fun setSound(on: Boolean) {
        _state.update { it.copy(withSound = on) }
        player.volume = if (on) 1f else 0f
    }

    fun setMode(mode: FitMode) = _state.update { it.copy(mode = mode) }

    fun save() {
        val s = _state.value
        if (s.progress != null) return
        _state.update { it.copy(progress = 0f, error = null) }
        viewModelScope.launch {
            maker.make(uri, s.startMs, s.endMs, s.mode, s.withSound && s.hasAudio) { p ->
                _state.update { it.copy(progress = p) }
            }.onSuccess { made ->
                getApplication<Application>().repository.addSticker(packId, made.sticker, made.sound, made.tray)
                _done.value = true
            }.onFailure { e ->
                _state.update { it.copy(progress = null, error = e.message ?: "Couldn't make the sticker.") }
            }
        }
    }

    override fun onCleared() {
        player.release()
    }
}

@Composable
fun VideoEditorScreen(packId: String, uri: Uri, onDone: () -> Unit, onBack: () -> Unit) {
    val app = LocalContext.current.applicationContext as Application
    val vm = viewModel(key = "video:$packId:$uri") { VideoEditorViewModel(app, packId, uri) }
    val state by vm.state.collectAsState()
    val done by vm.done.collectAsState()
    LaunchedEffect(done) { if (done) onDone() }

    VideoEditorContent(
        state = state,
        preview = { modifier ->
            ContentFrame(
                player = vm.player,
                modifier = modifier,
                contentScale = if (state.mode == FitMode.CROP) ContentScale.Crop else ContentScale.Fit,
            )
        },
        onTrimChange = vm::setTrim,
        onSoundToggle = vm::setSound,
        onModeChange = vm::setMode,
        onSave = vm::save,
        onBack = onBack,
    )
}
