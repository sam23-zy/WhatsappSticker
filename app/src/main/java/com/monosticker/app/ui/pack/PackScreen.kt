package com.monosticker.app.ui.pack

import android.content.ActivityNotFoundException
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.monosticker.app.data.PackType
import com.monosticker.app.data.PackValidator
import com.monosticker.app.data.Sticker
import com.monosticker.app.repository
import com.monosticker.app.ui.theme.Mono
import com.monosticker.app.ui.editor.VideoEditorUiState
import com.monosticker.app.whatsapp.WhatsApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun PackScreen(
    packId: String,
    onBack: () -> Unit,
    onEditPhoto: (Uri) -> Unit,
    onEditVideo: (List<Uri>) -> Unit,
) {
    val context = LocalContext.current
    val repo = context.repository
    val packs by repo.packs.collectAsState()
    val pack = packs.firstOrNull { it.id == packId }
    if (pack == null) {
        LaunchedEffect(Unit) { onBack() }
        return
    }

    var refresh by remember { mutableIntStateOf(0) }
    var added by remember { mutableStateOf(false) }
    var installed by remember { mutableStateOf(true) }
    LaunchedEffect(pack.imageDataVersion, refresh) {
        withContext(Dispatchers.IO) {
            installed = WhatsApp.isInstalled(context)
            added = WhatsApp.isPackAdded(context, pack.id)
        }
    }

    val addToWhatsApp = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { refresh++ }
    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> uri?.let(onEditPhoto) }
    // Several videos at once: they're merged into one sticker in the editor.
    val pickVideo = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(VideoEditorUiState.MAX_CLIPS)) { uris ->
        if (uris.isNotEmpty()) onEditVideo(uris)
    }

    val player = remember { ExoPlayer.Builder(context).build() }
    var playing by remember { mutableStateOf<String?>(null) }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_ENDED) playing = null
            }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener); player.release() }
    }

    var confirmDeleteSticker by remember { mutableStateOf<Sticker?>(null) }
    var confirmDeletePack by remember { mutableStateOf(false) }

    PackContent(
        pack = pack,
        issues = PackValidator.validate(pack) { repo.file(pack.id, it).length() },
        addedToWhatsApp = added,
        whatsAppInstalled = installed,
        imageModel = { repo.file(pack.id, it) },
        playingStickerId = playing,
        onBack = onBack,
        onAddToWhatsApp = {
            try {
                addToWhatsApp.launch(WhatsApp.addPackIntent(context, pack.id, pack.name))
            } catch (e: ActivityNotFoundException) {
                Toast.makeText(context, "WhatsApp isn't installed.", Toast.LENGTH_LONG).show()
            }
        },
        onAddSticker = {
            val type = if (pack.type == PackType.ANIMATED) {
                ActivityResultContracts.PickVisualMedia.VideoOnly
            } else {
                ActivityResultContracts.PickVisualMedia.ImageOnly
            }
            val request = PickVisualMediaRequest.Builder().setMediaType(type).build()
            if (pack.type == PackType.ANIMATED) pickVideo.launch(request) else pickPhoto.launch(request)
        },
        onStickerClick = { s ->
            val sound = s.soundFileName ?: return@PackContent
            player.setMediaItem(MediaItem.fromUri(Uri.fromFile(repo.file(pack.id, sound))))
            player.prepare()
            player.play()
            playing = s.id
        },
        onStickerLongClick = { confirmDeleteSticker = it },
        onDeletePack = { confirmDeletePack = true },
    )

    confirmDeleteSticker?.let { s ->
        AlertDialog(
            onDismissRequest = { confirmDeleteSticker = null },
            title = { Text("Delete this sticker?") },
            text = { Text("It also disappears from the pack in WhatsApp once the pack updates.") },
            confirmButton = {
                TextButton(onClick = { repo.removeSticker(pack.id, s.id); confirmDeleteSticker = null }) {
                    Text("Delete", color = Mono.Red)
                }
            },
            dismissButton = { TextButton(onClick = { confirmDeleteSticker = null }) { Text("Cancel") } },
        )
    }
    if (confirmDeletePack) {
        AlertDialog(
            onDismissRequest = { confirmDeletePack = false },
            title = { Text("Delete \"${pack.name}\"?") },
            text = { Text("All ${pack.stickers.size} stickers in this pack will be removed from the app.") },
            confirmButton = {
                // The "pack == null" branch above navigates back once the pack is gone.
                TextButton(onClick = { confirmDeletePack = false; repo.deletePack(pack.id) }) {
                    Text("Delete pack", color = Mono.Red)
                }
            },
            dismissButton = { TextButton(onClick = { confirmDeletePack = false }) { Text("Cancel") } },
        )
    }
}
