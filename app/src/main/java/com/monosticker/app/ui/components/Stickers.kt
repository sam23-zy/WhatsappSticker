package com.monosticker.app.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.monosticker.app.ui.theme.LocalMono
import com.monosticker.app.ui.theme.Mono

/** The yellow sound-wave dot WhatsApp also uses to mark sound stickers. */
@Composable
fun SoundBadge(modifier: Modifier = Modifier, size: Dp = 24.dp) {
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .background(Mono.Yellow)
            .semantics { contentDescription = "Sticker with sound" },
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = Mono.Black, modifier = Modifier.size(size * 0.66f))
    }
}

/** One sticker in a pack grid: the image on a quiet square, with sound badge and press handling. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun StickerTile(
    model: Any,
    hasSound: Boolean,
    playing: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val mono = LocalMono.current
    val shape = RoundedCornerShape(18.dp)
    Box(
        modifier
            .aspectRatio(1f)
            .clip(shape)
            .background(mono.raised)
            .border(if (playing) 2.dp else 1.dp, if (playing) Mono.Yellow else mono.hairline, shape)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick, onLongClickLabel = "Delete sticker"),
    ) {
        AsyncImage(
            model = model,
            contentDescription = "Sticker",
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize().padding(10.dp),
        )
        if (hasSound) SoundBadge(Modifier.align(Alignment.TopStart).padding(6.dp), size = 22.dp)
    }
}

/**
 * The signature element: a pack's first stickers as die-cut prints with a thick paper border,
 * fanned like a handful of real stickers.
 */
@Composable
fun FannedStack(models: List<Any>, modifier: Modifier = Modifier) {
    val mono = LocalMono.current
    val angles = listOf(-9f, 6f, -3f)
    val offsets = listOf(0f to 0.10f, 0.5f to 0f, 1f to 0.14f)
    BoxWithConstraints(modifier.aspectRatio(1.45f)) {
        val side = maxHeight * 0.78f
        val room = maxWidth - side
        if (models.isEmpty()) {
            Box(
                Modifier.offset(x = room * 0.5f, y = maxHeight * 0.1f).size(side).rotate(-6f)
                    .border(2.dp, mono.hairline, RoundedCornerShape(20.dp)),
            )
        }
        models.take(3).forEachIndexed { i, model ->
            val (ox, oy) = offsets[i]
            Box(
                Modifier
                    .offset(x = room * ox, y = maxHeight * oy)
                    .size(side)
                    .rotate(angles[i])
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color.White)
                    .border(1.dp, Color.Black.copy(alpha = 0.10f), RoundedCornerShape(20.dp))
                    .padding(5.dp),
            ) {
                AsyncImage(model = model, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxWidth().aspectRatio(1f))
            }
        }
    }
}
