package com.monosticker.app.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.monosticker.app.data.PackType
import com.monosticker.app.data.StickerPack
import com.monosticker.app.data.PackValidator
import com.monosticker.app.ui.components.FannedStack
import com.monosticker.app.ui.components.SoundBadge
import com.monosticker.app.ui.components.plural
import com.monosticker.app.ui.components.stickerCountLabel
import com.monosticker.app.ui.theme.LocalMono
import com.monosticker.app.ui.theme.Mono

@Composable
fun HomeContent(
    packs: List<StickerPack>,
    imageModel: (StickerPack, String) -> Any,
    onOpenPack: (String) -> Unit,
    onCreatePack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
        if (packs.isEmpty()) {
            EmptyHome(onCreatePack, Modifier.align(Alignment.Center))
            return@Box
        }
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 320.dp),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 120.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) { HomeHeader(packs.size) }
            items(packs, key = { it.id }) { pack ->
                PackCard(pack, models = pack.stickers.take(3).map { imageModel(pack, it.fileName) }, onClick = { onOpenPack(pack.id) })
            }
        }
        ExtendedFloatingActionButton(
            onClick = onCreatePack,
            icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
            text = { Text("New pack") },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            shape = RoundedCornerShape(50),
            modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp),
        )
    }
}

@Composable
private fun HomeHeader(count: Int) {
    Column(Modifier.padding(bottom = 8.dp)) {
        Text("Mono Sticker", style = MaterialTheme.typography.labelLarge, color = LocalMono.current.muted)
        Spacer(Modifier.height(6.dp))
        Text("Your sticker packs", style = MaterialTheme.typography.displaySmall)
        Spacer(Modifier.height(4.dp))
        Text(
            "${plural(count, "pack", "packs")}. Tap one to add stickers or send it to WhatsApp.",
            style = MaterialTheme.typography.bodyMedium,
            color = LocalMono.current.muted,
        )
    }
}

@Composable
private fun PackCard(pack: StickerPack, models: List<Any>, onClick: () -> Unit) {
    val mono = LocalMono.current
    val withSound = pack.stickers.count { it.soundFileName != null }
    val missing = PackValidator.MIN_STICKERS - pack.stickers.size
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = mono.raised,
        contentColor = MaterialTheme.colorScheme.onBackground,
        border = BorderStroke(1.dp, mono.hairline),
        modifier = Modifier.fillMaxWidth().clickable(onClickLabel = "Open pack", onClick = onClick),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            FannedStack(models, Modifier.width(132.dp))
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(pack.name, style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(4.dp))
                Text(stickerCountLabel(pack), style = MaterialTheme.typography.bodyMedium, color = mono.muted)
                if (withSound > 0) {
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SoundBadge(size = 18.dp)
                        Spacer(Modifier.width(6.dp))
                        Text("$withSound with sound", style = MaterialTheme.typography.labelMedium)
                    }
                } else if (pack.type == PackType.ANIMATED && pack.stickers.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text("No sound", style = MaterialTheme.typography.labelMedium, color = mono.muted)
                }
                if (missing > 0) {
                    Spacer(Modifier.height(8.dp))
                    Text("Needs $missing more for WhatsApp", style = MaterialTheme.typography.labelMedium, color = Mono.Red)
                }
            }
        }
    }
}

@Composable
private fun EmptyHome(onCreatePack: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier.widthIn(max = 360.dp).padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        FannedStack(emptyList(), Modifier.size(width = 160.dp, height = 110.dp))
        Spacer(Modifier.height(24.dp))
        Text("No packs yet", style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(
            "Make your first pack from photos or videos. Video stickers can bring their sound to WhatsApp.",
            style = MaterialTheme.typography.bodyLarge,
            color = LocalMono.current.muted,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
        OutlinedButton(onClick = onCreatePack, border = BorderStroke(1.dp, MaterialTheme.colorScheme.onBackground)) {
            Icon(Icons.Rounded.Add, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Create pack")
        }
    }
}
