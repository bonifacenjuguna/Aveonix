package com.aveonix.app.ui.theme

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.aveonix.app.data.ThemeMode
import com.aveonix.core.FileKind

private val Black = darkColorScheme(
    primary = Color(0xFFFFB547),
    error = Color(0xFFD43D34),
    onError = Color.White,
    errorContainer = Color(0xFF45201F),
    onErrorContainer = Color(0xFFFFE3E0),
    onPrimary = Color(0xFF1C1200),
    primaryContainer = Color(0xFF4A3714),
    onPrimaryContainer = Color(0xFFFFDDA8),
    secondaryContainer = Color(0xFF33260F),
    onSecondaryContainer = Color(0xFFFFDDA8),
    background = Color(0xFF1E1F28),
    onBackground = Color(0xFFF2EFE8),
    surface = Color(0xFF1E1F28),
    onSurface = Color(0xFFF2EFE8),
    onSurfaceVariant = Color(0xFFA5A099),
    surfaceContainerLow = Color(0xFF13141B),
    surfaceContainer = Color(0xFF191A22),
    surfaceContainerHigh = Color(0xFF2B2D39),
    surfaceContainerHighest = Color(0xFF353746),
    outlineVariant = Color(0xFF2B2D38),
)

private val Light = lightColorScheme(
    primary = Color(0xFF8A5300),
    error = Color(0xFFC3362E),
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF3B0907),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE2B5),
    onPrimaryContainer = Color(0xFF2C1A00),
    secondaryContainer = Color(0xFFFFE2B5),
    onSecondaryContainer = Color(0xFF2C1A00),
    background = Color(0xFFF2F3F7),
    onBackground = Color(0xFF17161A),
    surface = Color(0xFFF2F3F7),
    onSurface = Color(0xFF17161A),
    onSurfaceVariant = Color(0xFF5F5B55),
    surfaceContainerLow = Color(0xFFFCFCFE),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFE8EAF0),
    surfaceContainerHighest = Color(0xFFDDE0E8),
    outlineVariant = Color(0xFFE1E4EC),
)

@Composable
fun isDark(mode: ThemeMode): Boolean = mode != ThemeMode.LIGHT

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AveonixTheme(dark: Boolean, amoled: Boolean = false, content: @Composable () -> Unit) {
    val base = if (dark) Black else Light
    val blue = if (dark) Color(0xFF6EA8FF) else Color(0xFF1667D9)
    val soft = blue.copy(alpha = 0.18f).compositeOver(base.background)
    var scheme = base.copy(
        primary = blue, onPrimary = if (dark) Color.Black else Color.White,
        primaryContainer = soft, onPrimaryContainer = base.onBackground,
        secondaryContainer = soft, onSecondaryContainer = base.onBackground,
    )
    if (amoled) scheme = scheme.copy(background = Color.Black, surface = Color.Black, surfaceContainerLow = Color(0xFF111217), outlineVariant = Color(0xFF1E1F26), surfaceContainer = Color(0xFF141418), surfaceContainerHigh = Color(0xFF1C1C20), surfaceContainerHighest = Color(0xFF26262C))
    // Dark themes use a soft white: clear on black without glaring.
    if (dark) {
        val ink = Color(0xFFD8DAE1)
        val veil = Color.White.copy(alpha = 0.12f)
        scheme = scheme.copy(
            primary = ink, onPrimary = Color(0xFF16171D),
            primaryContainer = veil, onPrimaryContainer = ink,
            secondaryContainer = veil, onSecondaryContainer = ink,
            onBackground = ink, onSurface = ink, onSurfaceVariant = Color(0xFFA7AAB6),
        )
    }
    MaterialExpressiveTheme(
        colorScheme = scheme,
        motionScheme = if (LocalReducedMotion.current) MotionScheme.standard() else MotionScheme.expressive(),
    ) {
        val d = LocalDensity.current
        val t = MaterialTheme.typography
        // Everything sits a step smaller, with firmer headings.
        CompositionLocalProvider(LocalDensity provides d) {
        MaterialTheme(typography = t.copy(
            headlineLarge = t.headlineLarge.copy(fontWeight = FontWeight.Bold),
            headlineMedium = t.headlineMedium.copy(fontWeight = FontWeight.SemiBold),
            titleLarge = t.titleLarge.copy(fontWeight = FontWeight.SemiBold),
        )) {
        // Without this, Text and Icon default to black, which vanishes on the black theme.
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
            contentColor = MaterialTheme.colorScheme.onBackground,
            content = content,
        )
        }
        }
    }
}

/** One neutral ink for every file icon, so it follows Light, Dark and Black. */
@Composable
fun kindTint(@Suppress("UNUSED_PARAMETER") kind: FileKind): Color = MaterialTheme.colorScheme.onSurfaceVariant
