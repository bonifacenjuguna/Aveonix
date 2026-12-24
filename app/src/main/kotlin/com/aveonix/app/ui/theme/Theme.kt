package com.aveonix.app.ui.theme

import androidx.compose.ui.graphics.compositeOver
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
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
    error = Color(0xFFB3261E),
    errorContainer = Color(0xFF4A1512),
    onErrorContainer = Color(0xFFFFFFFF),
    onPrimary = Color(0xFF1C1200),
    secondaryContainer = Color(0xFF33260F),
    onSecondaryContainer = Color(0xFFFFDDA8),
    background = Color.Black,
    onBackground = Color(0xFFF2EFE8),
    surface = Color.Black,
    onSurface = Color(0xFFF2EFE8),
    onSurfaceVariant = Color(0xFFA5A099),
    surfaceContainerLow = Color(0xFF0E0E10),
    surfaceContainer = Color(0xFF151518),
    surfaceContainerHigh = Color(0xFF1F1F23),
    outlineVariant = Color(0xFF2B2B30),
)

private val Light = lightColorScheme(
    primary = Color(0xFF8A5300),
    error = Color(0xFFF2A49E),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF3B0907),
    onPrimary = Color.White,
    secondaryContainer = Color(0xFFFFE2B5),
    onSecondaryContainer = Color(0xFF2C1A00),
    background = Color(0xFFF5F3EE),
    onBackground = Color(0xFF17161A),
    surface = Color(0xFFF5F3EE),
    onSurface = Color(0xFF17161A),
    onSurfaceVariant = Color(0xFF5F5B55),
    surfaceContainerLow = Color(0xFFFCFBF8),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFEBE8E1),
    outlineVariant = Color(0xFFDDD9D0),
)

@Composable
fun isDark(mode: ThemeMode): Boolean = when (mode) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.BLACK -> true
}

@Composable
fun AveonixTheme(dark: Boolean, accent: Int = 0, content: @Composable () -> Unit) {
    val base = if (dark) Black else Light
    val scheme = if (accent == 0) base else {
        val pair = Accents[accent.coerceIn(Accents.indices)]
        val main = if (dark) pair.first else pair.second
        val soft = main.copy(alpha = 0.24f).compositeOver(base.background)
        base.copy(
            primary = main, onPrimary = if (dark) Color.Black else Color.White,
            primaryContainer = soft, onPrimaryContainer = base.onBackground,
            secondaryContainer = soft, onSecondaryContainer = base.onBackground,
        )
    }
    MaterialTheme(colorScheme = scheme) {
        // Without this, Text and Icon default to black, which vanishes on the black theme.
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
            contentColor = MaterialTheme.colorScheme.onBackground,
            content = content,
        )
    }
}

/** Accent choices: the colour on black, then its darker form for light. */
val Accents = listOf(
    Color(0xFFFFB547) to Color(0xFF8A5300),
    Color(0xFF5BD6FF) to Color(0xFF00658A),
    Color(0xFFB69CFF) to Color(0xFF5B3FB5),
    Color(0xFF5FE0A0) to Color(0xFF006C43),
    Color(0xFFFF7FA8) to Color(0xFFA8235A),
)

/** Each file family has its own colour, so a folder can be read at a glance. */
fun kindTint(kind: FileKind): Color = when (kind) {
    FileKind.FOLDER -> Color(0xFFE59A24)
    FileKind.IMAGE -> Color(0xFF159F96)
    FileKind.VIDEO -> Color(0xFFE4604E)
    FileKind.AUDIO -> Color(0xFF8E6BE8)
    FileKind.DOCUMENT -> Color(0xFF3F82D8)
    FileKind.ARCHIVE -> Color(0xFF8C8A2E)
    FileKind.APP -> Color(0xFF3F9B55)
    FileKind.OTHER -> Color(0xFF7D7A75)
}
