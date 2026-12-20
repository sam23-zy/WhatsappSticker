package com.monosticker.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.monosticker.app.R

/** Colour is reserved for meaning: green = act/WhatsApp, yellow = motion/sound, red = destroy/error. */
object Mono {
    val Black = Color(0xFF000000)
    val White = Color(0xFFFFFFFF)
    val Gray = Color(0xFF8E8E93)
    val Green = Color(0xFF25D366)
    val Yellow = Color(0xFFFFD60A)
    val Red = Color(0xFFFF453A)
}

@Immutable
data class MonoPalette(
    val ink: Color,
    val paper: Color,
    val muted: Color,
    val hairline: Color,
    val raised: Color,
)

val LocalMono = staticCompositionLocalOf {
    MonoPalette(Mono.White, Mono.Black, Mono.Gray, Mono.White.copy(alpha = 0.16f), Mono.White.copy(alpha = 0.06f))
}

val Bricolage = FontFamily(
    Font(R.font.bricolage_regular, FontWeight.Normal),
    Font(R.font.bricolage_semibold, FontWeight.SemiBold),
    Font(R.font.bricolage_extrabold, FontWeight.ExtraBold),
)

private val typography = Typography(
    displaySmall = TextStyle(fontFamily = Bricolage, fontWeight = FontWeight.ExtraBold, fontSize = 40.sp, lineHeight = 42.sp, letterSpacing = (-0.03).em),
    headlineMedium = TextStyle(fontFamily = Bricolage, fontWeight = FontWeight.ExtraBold, fontSize = 28.sp, lineHeight = 32.sp, letterSpacing = (-0.02).em),
    titleLarge = TextStyle(fontFamily = Bricolage, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 26.sp),
    titleMedium = TextStyle(fontFamily = Bricolage, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, lineHeight = 22.sp),
    bodyLarge = TextStyle(fontFamily = Bricolage, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontFamily = Bricolage, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
    labelLarge = TextStyle(fontFamily = Bricolage, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 20.sp),
    labelMedium = TextStyle(fontFamily = Bricolage, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, lineHeight = 16.sp),
    labelSmall = TextStyle(fontFamily = Bricolage, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, lineHeight = 14.sp),
)

@Composable
fun MonoTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val palette = if (darkTheme) {
        MonoPalette(Mono.White, Mono.Black, Mono.Gray, Mono.White.copy(alpha = 0.16f), Mono.White.copy(alpha = 0.07f))
    } else {
        MonoPalette(Mono.Black, Mono.White, Color(0xFF6C6C70), Mono.Black.copy(alpha = 0.14f), Mono.Black.copy(alpha = 0.04f))
    }
    val scheme = if (darkTheme) {
        darkColorScheme(
            primary = Mono.White, onPrimary = Mono.Black,
            secondary = Mono.Green, onSecondary = Mono.Black,
            tertiary = Mono.Yellow, onTertiary = Mono.Black,
            error = Mono.Red, onError = Mono.Black,
            background = Mono.Black, onBackground = Mono.White,
            surface = Mono.Black, onSurface = Mono.White,
            surfaceVariant = palette.raised, onSurfaceVariant = Mono.Gray,
            surfaceContainer = Color(0xFF1C1C1E), surfaceContainerHigh = Color(0xFF242426),
            surfaceContainerHighest = Color(0xFF2C2C2E),
            outline = palette.hairline, outlineVariant = palette.hairline,
        )
    } else {
        lightColorScheme(
            primary = Mono.Black, onPrimary = Mono.White,
            secondary = Mono.Green, onSecondary = Mono.Black,
            tertiary = Mono.Yellow, onTertiary = Mono.Black,
            error = Color(0xFFD70015), onError = Mono.White,
            background = Mono.White, onBackground = Mono.Black,
            surface = Mono.White, onSurface = Mono.Black,
            surfaceVariant = palette.raised, onSurfaceVariant = palette.muted,
            surfaceContainer = Color(0xFFF2F2F7), surfaceContainerHigh = Color(0xFFEBEBF0),
            surfaceContainerHighest = Color(0xFFE5E5EA),
            outline = palette.hairline, outlineVariant = palette.hairline,
        )
    }
    androidx.compose.runtime.CompositionLocalProvider(LocalMono provides palette) {
        MaterialTheme(colorScheme = scheme, typography = typography) {
            // Screens draw straight on the background, not inside a Surface, so set ink here.
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.material3.LocalContentColor provides scheme.onBackground,
                content = content,
            )
        }
    }
}
