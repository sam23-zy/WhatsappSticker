package com.monosticker.app.ui.editor

import android.app.Application
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.media3.ui.compose.SURFACE_TYPE_TEXTURE_VIEW
import com.monosticker.app.media.ClipCut
import com.monosticker.app.media.EditTools
import com.monosticker.app.media.FitMode
import com.monosticker.app.media.VideoStickerMaker
import com.monosticker.app.repository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(FlowPreview::class)
class VideoEditorViewModel(app: Application, private val packId: String, uris: List<Uri>) : AndroidViewModel(app) {

    private val maker = VideoStickerMaker(app)
    val player: ExoPlayer = ExoPlayer.Builder(app).build().apply {
        repeatMode = Player.REPEAT_MODE_ALL
        playWhenReady = true
    }

    private val _state = MutableStateFlow(VideoEditorUiState())
    val state = _state.asStateFlow()
    private val _done = MutableStateFlow(false)
    val done = _done.asStateFlow()

    init {
        addClips(uris)
        // The preview plays every cut back to back; rebuilt once a drag settles.
        viewModelScope.launch {
            _state.map { it.clips }.distinctUntilChanged().debounce(250).collect { clips ->
                if (clips.isEmpty()) return@collect
                player.setMediaItems(
                    clips.map { c ->
                        MediaItem.Builder()
                            .setUri(c.uri)
                            .setClippingConfiguration(
                                MediaItem.ClippingConfiguration.Builder()
                                    .setStartPositionMs(c.startMs)
                                    .setEndPositionMs(c.endMs)
                                    .build(),
                            )
                            .build()
                    },
                    _state.value.selected.coerceIn(clips.indices), 0L,
                )
                player.prepare()
                player.play()
            }
        }
    }

    fun addClips(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val probed = uris.mapNotNull { uri -> probe(uri) }
            _state.update {
                it.addClips(probed).copy(
                    error = if (probed.size < uris.size) "Couldn't read one of the videos." else null,
                    selected = if (it.clips.isEmpty()) 0 else it.clips.size.coerceAtMost(VideoEditorUiState.MAX_CLIPS - 1),
                )
            }
        }
    }

    private suspend fun probe(uri: Uri): ClipUi? {
        val info = runCatching { maker.probe(uri) }.getOrNull()
        val duration = info?.durationMs?.takeIf { it > 0 } ?: retrieverDuration(uri) ?: return null
        return ClipUi(uri.toString(), duration, 0, duration, info?.hasAudio ?: true)
    }

    private suspend fun retrieverDuration(uri: Uri): Long? = withContext(Dispatchers.IO) {
        runCatching {
            MediaMetadataRetriever().run {
                try {
                    setDataSource(getApplication(), uri)
                    extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
                } finally {
                    release()
                }
            }
        }.getOrNull()?.takeIf { it > 0 }
    }

    fun select(index: Int) {
        _state.update { it.copy(selected = index) }
        if (index < player.mediaItemCount) player.seekTo(index, 0L)
    }

    fun setTrim(range: ClosedFloatingPointRange<Float>) =
        _state.update { it.withTrim(range.start, range.endInclusive).copy(error = null) }

    fun moveClip(index: Int, delta: Int) = _state.update { it.moveClip(index, delta) }

    fun removeClip(index: Int) = _state.update { it.removeClip(index) }

    fun setTools(tools: EditTools) {
        _state.update { it.withTools(tools) }
        player.setPlaybackSpeed(tools.speed)
    }

    fun setSound(on: Boolean) {
        _state.update { it.copy(withSound = on) }
        player.volume = if (on) 1f else 0f
    }

    fun setMode(mode: FitMode) = _state.update { it.copy(mode = mode) }

    fun save() {
        val s = _state.value
        if (s.progress != null || s.clips.isEmpty()) return
        _state.update { it.copy(progress = 0f, error = null) }
        player.pause()
        viewModelScope.launch {
            val cuts = s.clips.map { ClipCut(Uri.parse(it.uri), it.startMs, it.endMs) }
            maker.make(cuts, s.mode, s.tools, s.withSound && s.hasAudio) { p ->
                _state.update { it.copy(progress = p) }
            }.onSuccess { made ->
                getApplication<Application>().repository.addSticker(packId, made.sticker, made.sound, made.tray)
                _done.value = true
            }.onFailure { e ->
                _state.update { it.copy(progress = null, error = e.message ?: "Couldn't make the sticker.") }
                player.play()
            }
        }
    }

    override fun onCleared() {
        player.release()
    }
}

@Composable
fun VideoEditorScreen(packId: String, uris: List<Uri>, onDone: () -> Unit, onBack: () -> Unit) {
    val app = LocalContext.current.applicationContext as Application
    val vm = viewModel(key = "video:$packId:${uris.hashCode()}") { VideoEditorViewModel(app, packId, uris) }
    val state by vm.state.collectAsState()
    val done by vm.done.collectAsState()
    LaunchedEffect(done) { if (done) onDone() }
    val pickMore = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(VideoEditorUiState.MAX_CLIPS),
    ) { picked -> vm.addClips(picked) }

    VideoEditorContent(
        state = state,
        preview = { modifier ->
            ContentFrame(
                player = vm.player,
                modifier = modifier,
                // A TextureView, so rotation, mirror and look can be previewed on it.
                surfaceType = SURFACE_TYPE_TEXTURE_VIEW,
                contentScale = if (state.mode == FitMode.CROP) ContentScale.Crop else ContentScale.Fit,
            )
        },
        actions = VideoEditorActions(
            onSelectClip = vm::select,
            onAddClips = {
                pickMore.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
            },
            onMoveClip = vm::moveClip,
            onRemoveClip = vm::removeClip,
            onTrimChange = vm::setTrim,
            onToolsChange = vm::setTools,
            onSoundToggle = vm::setSound,
            onModeChange = vm::setMode,
            onSave = vm::save,
            onBack = onBack,
        ),
    )
}
