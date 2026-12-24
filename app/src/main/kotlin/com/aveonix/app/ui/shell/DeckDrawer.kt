package com.aveonix.app.ui.shell

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.aveonix.app.R
import com.aveonix.app.ui.theme.LocalReducedMotion
import com.aveonix.app.ui.theme.Motion
import kotlinx.coroutines.launch

/**
 * A side drawer behind the current screen. The screen scales and tilts back as a
 * sheet; drag it to stop or reverse the movement halfway.
 */
@Composable
fun DeckDrawer(
    open: Boolean,
    onClose: () -> Unit,
    drawer: @Composable (progress: () -> Float) -> Unit,
    content: @Composable () -> Unit,
) {
    val reduced = LocalReducedMotion.current
    val progress = remember { Animatable(if (open) 1f else 0f) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(open, reduced) {
        progress.animateTo(if (open) 1f else 0f, if (reduced) Motion.fade() else Motion.smooth())
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainer)) {
        val drawerWidth = minOf(maxWidth * 0.78f, 340.dp)
        val widthPx = with(LocalDensity.current) { drawerWidth.toPx() }
        val visible by remember { derivedStateOf { progress.value > 0.001f } }

        if (visible) {
            Box(Modifier.width(drawerWidth).fillMaxHeight()) { drawer { progress.value } }
        }

        if (visible && !reduced) {
            // Two more sheets fan out behind the screen, so it reads as a deck.
            val tint = MaterialTheme.colorScheme.primary
            listOf(2, 1).forEach { depth ->
                Box(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val p = progress.value.coerceIn(0f, 1f)
                            translationX = (widthPx - depth * 18.dp.toPx()) * p
                            scaleX = 1f - (0.14f + depth * 0.06f) * p
                            scaleY = scaleX
                            rotationY = -12f * p
                            transformOrigin = TransformOrigin(0f, 0.5f)
                            cameraDistance = 14f * density
                        }
                        .background(tint.copy(alpha = 0.3f / depth), RoundedCornerShape(28.dp)),
                )
            }
        }

        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val p = progress.value.coerceIn(0f, 1f)
                    translationX = widthPx * p
                    if (!reduced) {
                        scaleX = 1f - 0.14f * p
                        scaleY = 1f - 0.14f * p
                        rotationY = -12f * p
                    }
                    transformOrigin = TransformOrigin(0f, 0.5f)
                    cameraDistance = 14f * density
                    shape = RoundedCornerShape((28 * p).dp)
                    clip = p > 0f
                    shadowElevation = 24f * p
                },
        ) {
            content()
            if (visible) {
                val label = stringResource(R.string.close_menu)
                // Catches taps and drags on the tilted screen while the drawer is out.
                Box(
                    Modifier
                        .fillMaxSize()
                        .draggable(
                            orientation = Orientation.Horizontal,
                            state = rememberDraggableState { delta ->
                                scope.launch {
                                    progress.snapTo((progress.value + delta / widthPx).coerceIn(0f, 1f))
                                }
                            },
                            onDragStopped = { velocity ->
                                if (velocity < -400f || progress.value < 0.5f) {
                                    onClose()
                                    progress.animateTo(0f, Motion.smooth())
                                } else {
                                    progress.animateTo(1f, Motion.smooth())
                                }
                            },
                        )
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClickLabel = label,
                            onClick = onClose,
                        ),
                )
            }
        }
    }

    BackHandler(enabled = open, onBack = onClose)
}
