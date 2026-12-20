package com.monosticker.app.ui.pack

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Photo
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.monosticker.app.data.PackIssue
import com.monosticker.app.data.PackType
import com.monosticker.app.data.PackValidator
import com.monosticker.app.data.Sticker
import com.monosticker.app.data.StickerPack
import com.monosticker.app.ui.components.StickerTile
import com.monosticker.app.ui.components.message
import com.monosticker.app.ui.components.stickerCountLabel
import com.monosticker.app.ui.theme.LocalMono
import com.monosticker.app.ui.theme.Mono

@Composable
fun PackContent(
    pack: StickerPack,
    issues: List<PackIssue>,
    addedToWhatsApp: Boolean,
    whatsAppInstalled: Boolean,
    imageModel: (String) -> Any,
    onBack: () -> Unit,
    onAddToWhatsApp: () -> Unit,
    onAddSticker: () -> Unit,
    onStickerClick: (Sticker) -> Unit,
    onStickerLongClick: (Sticker) -> Unit,
    onDeletePack: () -> Unit,
    modifier: Modifier = Modifier,
    playingStickerId: String? = null,
) {
    BoxWithConstraints(modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
        val wide = maxWidth >= 720.dp
        Column(Modifier.fillMaxSize()) {
            PackTopBar(onBack, onDeletePack)
            if (wide) {
                Row(Modifier.fillMaxSize().padding(horizontal = 24.dp)) {
                    Column(Modifier.width(340.dp).padding(top = 8.dp)) {
                        PackHeader(pack, issues, addedToWhatsApp, whatsAppInstalled, onAddToWhatsApp)
                    }
                    Spacer(Modifier.width(32.dp))
                    StickerGrid(pack, imageModel, playingStickerId, onAddSticker, onStickerClick, onStickerLongClick, header = null, modifier = Modifier.weight(1f))
                }
            } else {
                StickerGrid(
                    pack, imageModel, playingStickerId, onAddSticker, onStickerClick, onStickerLongClick,
                    header = { PackHeader(pack, issues, addedToWhatsApp, whatsAppInstalled, onAddToWhatsApp) },
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
            }
        }
    }
}

@Composable
private fun PackTopBar(onBack: () -> Unit, onDeletePack: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Kembali") }
        Spacer(Modifier.weight(1f))
        Box {
            IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, contentDescription = "Menu paket") }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(
                    text = { Text("Hapus paket", color = Mono.Red) },
                    onClick = { menu = false; onDeletePack() },
                )
            }
        }
    }
}

@Composable
private fun PackHeader(
    pack: StickerPack,
    issues: List<PackIssue>,
    added: Boolean,
    whatsAppInstalled: Boolean,
    onAddToWhatsApp: () -> Unit,
) {
    val mono = LocalMono.current
    Column(Modifier.fillMaxWidth().padding(bottom = 20.dp)) {
        TypeChip(pack.type)
        Spacer(Modifier.height(12.dp))
        Text(pack.name, style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(4.dp))
        Text("${stickerCountLabel(pack)}, oleh ${pack.publisher}", style = MaterialTheme.typography.bodyMedium, color = mono.muted)
        Spacer(Modifier.height(20.dp))

        val ready = issues.isEmpty() && whatsAppInstalled
        if (added) {
            OutlinedButton(
                onClick = onAddToWhatsApp,
                enabled = ready,
                border = BorderStroke(1.dp, Mono.Green),
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) {
                Icon(Icons.Rounded.Check, contentDescription = null, tint = Mono.Green)
                Spacer(Modifier.width(8.dp))
                Text("Sudah di WhatsApp", color = MaterialTheme.colorScheme.onBackground)
            }
        } else {
            Button(
                onClick = onAddToWhatsApp,
                enabled = ready,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Mono.Green,
                    contentColor = Mono.Black,
                    disabledContainerColor = mono.raised,
                    disabledContentColor = mono.muted,
                ),
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) { Text("Tambah ke WhatsApp") }
        }

        val notes = buildList {
            if (!whatsAppInstalled) add("WhatsApp belum terpasang di HP ini.")
            addAll(issues.map { it.message(pack) })
        }
        notes.forEach { note ->
            Spacer(Modifier.height(10.dp))
            Text(note, style = MaterialTheme.typography.bodyMedium, color = mono.muted)
        }
        if (pack.type == PackType.ANIMATED) {
            Spacer(Modifier.height(10.dp))
            Text(
                "Suara stiker butuh WhatsApp versi terbaru. Ketuk stiker bersuara untuk mendengarnya, tahan untuk menghapus.",
                style = MaterialTheme.typography.bodyMedium,
                color = mono.muted,
            )
        } else {
            Spacer(Modifier.height(10.dp))
            Text("Tahan stiker untuk menghapus.", style = MaterialTheme.typography.bodyMedium, color = mono.muted)
        }
    }
}

@Composable
private fun TypeChip(type: PackType) {
    val animated = type == PackType.ANIMATED
    val color = if (animated) Mono.Yellow else LocalMono.current.muted
    Row(
        Modifier
            .clip(RoundedCornerShape(50))
            .border(1.dp, color, RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(if (animated) Icons.Rounded.Movie else Icons.Rounded.Photo, contentDescription = null, tint = color, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(6.dp))
        Text(if (animated) "Video bergerak" else "Foto", style = MaterialTheme.typography.labelMedium, color = color)
    }
}

@Composable
private fun StickerGrid(
    pack: StickerPack,
    imageModel: (String) -> Any,
    playingStickerId: String?,
    onAddSticker: () -> Unit,
    onStickerClick: (Sticker) -> Unit,
    onStickerLongClick: (Sticker) -> Unit,
    header: (@Composable () -> Unit)?,
    modifier: Modifier = Modifier,
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 104.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 32.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier.fillMaxSize(),
    ) {
        if (header != null) item(span = { GridItemSpan(maxLineSpan) }) { header() }
        item(span = { GridItemSpan(maxLineSpan) }) {
            Text(
                "${pack.stickers.size} dari ${PackValidator.MAX_STICKERS}",
                style = MaterialTheme.typography.labelMedium,
                color = LocalMono.current.muted,
            )
        }
        if (pack.stickers.size < PackValidator.MAX_STICKERS) {
            item(key = "add") { AddTile(pack.type, onAddSticker) }
        }
        items(pack.stickers, key = { it.id }) { s ->
            StickerTile(
                model = imageModel(s.fileName),
                hasSound = s.soundFileName != null,
                playing = s.id == playingStickerId,
                onClick = { onStickerClick(s) },
                onLongClick = { onStickerLongClick(s) },
            )
        }
    }
}

@Composable
private fun AddTile(type: PackType, onClick: () -> Unit) {
    val mono = LocalMono.current
    val shape = RoundedCornerShape(18.dp)
    Column(
        Modifier
            .aspectRatio(1f)
            .clip(shape)
            .border(1.5.dp, MaterialTheme.colorScheme.onBackground, shape)
            .clickable(onClickLabel = "Tambah stiker", onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(28.dp))
        Spacer(Modifier.height(4.dp))
        Text(if (type == PackType.ANIMATED) "Dari video" else "Dari foto", style = MaterialTheme.typography.labelMedium, color = mono.ink)
    }
}
