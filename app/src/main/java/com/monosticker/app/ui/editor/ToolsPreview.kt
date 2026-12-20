package com.monosticker.app.ui.editor

import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect
import android.os.Build
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.monosticker.app.media.EditTools
import com.monosticker.app.media.FfmpegCommands
import com.monosticker.app.media.TextPosition
import com.monosticker.app.media.VideoEffect
import com.monosticker.app.ui.theme.Bricolage

/**
 * Shows the edits live on top of the player: rotation, mirror and look on the video layer
 * (look needs Android 12+), and the caption drawn the way FFmpeg will burn it in.
 */
@Composable
fun ToolsPreview(tools: EditTools, modifier: Modifier, content: @Composable (Modifier) -> Unit) {
    BoxWithConstraints(modifier) {
        val effect = remember(tools.effect) { lookEffect(tools.effect) }
        content(
            Modifier.fillMaxSize().graphicsLayer {
                // FFmpeg rotates, then mirrors; graphicsLayer mirrors first, so turn the other way.
                rotationZ = (if (tools.flip) -tools.rotation else tools.rotation).toFloat()
                scaleX = if (tools.flip) -1f else 1f
                renderEffect = effect
            },
        )
        val caption = tools.text.trim()
        if (caption.isNotEmpty()) {
            val scale = maxWidth / FfmpegCommands.STICKER_SIZE.dp
            val density = LocalDensity.current
            val size = with(density) { (FfmpegCommands.textFontSize(caption) * scale).dp.toSp() }
            val stroke = with(density) { (10 * scale).dp.toPx() }
            val style = TextStyle(fontFamily = Bricolage, fontWeight = FontWeight.ExtraBold, fontSize = size, textAlign = TextAlign.Center)
            val align = if (tools.textPosition == TextPosition.TOP) Alignment.TopCenter else Alignment.BottomCenter
            Box(Modifier.align(align).padding(vertical = (24 * scale).dp, horizontal = 8.dp)) {
                Text(caption, maxLines = 1, softWrap = false, style = style.copy(color = Color(tools.textColor.border), drawStyle = Stroke(width = stroke)))
                Text(caption, maxLines = 1, softWrap = false, style = style.copy(color = Color(tools.textColor.fill)))
            }
        }
    }
}

private fun lookEffect(effect: VideoEffect): androidx.compose.ui.graphics.RenderEffect? {
    if (Build.VERSION.SDK_INT < 31 || effect == VideoEffect.NONE) return null
    val matrix = ColorMatrix().apply { setSaturation(if (effect == VideoEffect.MONO) 0f else 1.4f) }
    return RenderEffect.createColorFilterEffect(ColorMatrixColorFilter(matrix)).asComposeRenderEffect()
}
