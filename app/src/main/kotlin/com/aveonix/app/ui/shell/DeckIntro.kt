package com.aveonix.app.ui.shell

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.aveonix.app.ui.theme.Motion

/** The top sheet of the Deck rises, the others settle behind it, then all give way. */
@Composable
fun DeckIntro(onDone: () -> Unit) {
    val sheets = remember { List(3) { Animatable(0f) } }
    val exit = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        sheets[0].animateTo(1f, Motion.playful())
        sheets[1].animateTo(1f, Motion.quick())
        sheets[2].animateTo(1f, Motion.quick())
        exit.animateTo(1f, Motion.smooth())
        onDone()
    }

    val colors = MaterialTheme.colorScheme
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = (1f - exit.value).coerceIn(0f, 1f) }
            .background(colors.background),
        contentAlignment = Alignment.Center,
    ) {
        // Back sheets are drawn first.
        for (index in 2 downTo 0) {
            Box(
                Modifier
                    .size(width = 150.dp, height = 190.dp)
                    .graphicsLayer {
                        val p = sheets[index].value
                        val grow = 1f - index * 0.1f + exit.value * 0.6f
                        scaleX = grow
                        scaleY = grow
                        translationY = (1f - p) * 260.dp.toPx() - index * 34.dp.toPx() * p
                        alpha = p.coerceIn(0f, 1f) * (1f - index * 0.3f)
                    }
                    .background(colors.primary, RoundedCornerShape(24.dp)),
            )
        }
    }
}
