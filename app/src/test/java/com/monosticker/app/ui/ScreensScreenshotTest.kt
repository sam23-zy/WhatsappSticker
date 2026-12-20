package com.monosticker.app.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import coil3.asImage
import coil3.compose.AsyncImagePreviewHandler
import coil3.compose.LocalAsyncImagePreviewHandler
import com.github.takahirom.roborazzi.captureRoboImage
import com.monosticker.app.data.PackIssue
import com.monosticker.app.data.PackType
import com.monosticker.app.data.Sticker
import com.monosticker.app.data.StickerPack
import com.monosticker.app.media.EditTools
import com.monosticker.app.media.FitMode
import com.monosticker.app.media.TextColor
import com.monosticker.app.media.TextPosition
import com.monosticker.app.media.VideoEffect
import com.monosticker.app.ui.editor.ClipUi
import com.monosticker.app.ui.editor.VideoEditorActions
import com.monosticker.app.ui.editor.VideoEditorContent
import com.monosticker.app.ui.editor.VideoEditorUiState
import com.monosticker.app.ui.home.HomeContent
import com.monosticker.app.ui.pack.PackContent
import com.monosticker.app.ui.theme.MonoTheme
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScreensScreenshotTest {

    private val palette = listOf(0xFFFFD60A, 0xFF25D366, 0xFFFF453A, 0xFF64D2FF, 0xFFBF5AF2, 0xFFFF9F0A)

    /** A fake sticker drawing: a coloured face, enough to judge layout in screenshots. */
    private fun fakeSticker(seed: Int): Bitmap {
        val b = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = palette[seed % palette.size].toInt()
        c.drawCircle(128f, 128f, 110f, p)
        p.color = Color.BLACK
        c.drawCircle(92f, 105f, 14f, p)
        c.drawCircle(164f, 105f, 14f, p)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 12f
        c.drawArc(78f, 110f, 178f, 190f, 20f, 140f, false, p)
        return b
    }

    private val previews = AsyncImagePreviewHandler { request ->
        fakeSticker((request.data as String).hashCode().mod(6)).asImage()
    }

    private fun pack(name: String, type: PackType, count: Int, sounds: Boolean = false) = StickerPack(
        id = name, name = name, publisher = "Mono", type = type, trayFileName = "tray.png",
        stickers = (1..count).map { Sticker("$name$it", "$name$it.webp", if (sounds && it % 2 == 1) "$name$it.opus" else null) },
    )

    private val packs = listOf(
        pack("Cat chaos", PackType.ANIMATED, 7, sounds = true),
        pack("Office reactions", PackType.STATIC, 12),
        pack("Just started", PackType.STATIC, 1),
    )

    private fun shot(name: String, dark: Boolean, qualifiers: String, content: @Composable () -> Unit) {
        RuntimeEnvironment.setQualifiers(qualifiers)
        captureRoboImage("screenshots/$name.png") {
            CompositionLocalProvider(
                LocalInspectionMode provides true,
                LocalAsyncImagePreviewHandler provides previews,
            ) {
                MonoTheme(darkTheme = dark) {
                    Box(Modifier.fillMaxSize().background(androidx.compose.material3.MaterialTheme.colorScheme.background)) {
                        content()
                    }
                }
            }
        }
    }

    private val phone = "w400dp-h860dp-xxhdpi"
    private val tablet = "w1000dp-h700dp-xhdpi"

    @Test fun home_dark_phone() = shot("home_dark_phone", true, phone) {
        HomeContent(packs, imageModel = { _, n -> n }, onOpenPack = {}, onCreatePack = {})
    }

    @Test fun home_light_phone() = shot("home_light_phone", false, phone) {
        HomeContent(packs, imageModel = { _, n -> n }, onOpenPack = {}, onCreatePack = {})
    }

    @Test fun home_empty_phone() = shot("home_empty_phone", true, phone) {
        HomeContent(emptyList(), imageModel = { _, n -> n }, onOpenPack = {}, onCreatePack = {})
    }

    @Test fun home_dark_tablet() = shot("home_dark_tablet", true, tablet) {
        HomeContent(packs, imageModel = { _, n -> n }, onOpenPack = {}, onCreatePack = {})
    }

    @Test fun pack_ready_phone() = shot("pack_ready_phone", true, phone) {
        PackContent(
            pack = packs[0], issues = emptyList(), addedToWhatsApp = false, whatsAppInstalled = true,
            imageModel = { it }, onBack = {}, onAddToWhatsApp = {}, onAddSticker = {},
            onStickerClick = {}, onStickerLongClick = {}, onDeletePack = {},
        )
    }

    @Test fun pack_incomplete_light_phone() = shot("pack_incomplete_light_phone", false, phone) {
        PackContent(
            pack = packs[2], issues = listOf(PackIssue.TooFew(3)), addedToWhatsApp = false, whatsAppInstalled = true,
            imageModel = { it }, onBack = {}, onAddToWhatsApp = {}, onAddSticker = {},
            onStickerClick = {}, onStickerLongClick = {}, onDeletePack = {},
        )
    }

    @Test fun pack_tablet() = shot("pack_tablet", true, tablet) {
        PackContent(
            pack = packs[1], issues = emptyList(), addedToWhatsApp = true, whatsAppInstalled = true,
            imageModel = { it }, onBack = {}, onAddToWhatsApp = {}, onAddSticker = {},
            onStickerClick = {}, onStickerLongClick = {}, onDeletePack = {},
        )
    }

    private val editorState = VideoEditorUiState(
        clips = listOf(
            ClipUi("clip-a", 14_000, 2_000, 6_500, hasAudio = true),
            ClipUi("clip-b", 6_000, 0, 3_000, hasAudio = false),
            ClipUi("clip-c", 9_000, 1_000, 2_500, hasAudio = true),
        ),
        selected = 1,
        tools = EditTools(speed = 1.5f, effect = VideoEffect.MONO, boomerang = false, text = "MONDAY MOOD", textColor = TextColor.YELLOW),
        mode = FitMode.CROP,
    )

    @Composable private fun fakePreview(modifier: Modifier) {
        Box(modifier.background(androidx.compose.ui.graphics.Color(0xFF2C2C2E)))
    }

    @Test fun video_editor_phone() = shot("video_editor_phone", true, phone) {
        VideoEditorContent(editorState, preview = { fakePreview(it) }, actions = VideoEditorActions())
    }

    /** Tall enough to show the whole tools column. */
    @Test fun video_editor_tools_light_phone() = shot("video_editor_tools_light_phone", false, "w400dp-h2200dp-xhdpi") {
        VideoEditorContent(
            editorState.withTools(editorState.tools.copy(boomerang = true, rotation = 90, textPosition = TextPosition.TOP)),
            preview = { fakePreview(it) }, actions = VideoEditorActions(),
        )
    }

    @Test fun video_editor_saving_tablet() = shot("video_editor_saving_tablet", true, tablet) {
        VideoEditorContent(editorState.copy(progress = 0.45f), preview = { fakePreview(it) }, actions = VideoEditorActions())
    }
}
