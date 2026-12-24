package com.aveonix.app.ui.actions

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.aveonix.app.ui.theme.LocalReducedMotion
import com.aveonix.app.ui.theme.Motion
import kotlin.math.*
import kotlinx.coroutines.launch

/** A message you can throw off either side, leaving a comet trail. */
@Composable
fun FlingToast(data: SnackbarData) {
    val x = remember(data) { Animatable(0f) }
    var width by remember { mutableFloatStateOf(1f) }
    val scope = rememberCoroutineScope()
    val color = MaterialTheme.colorScheme.primary
    val reduced = LocalReducedMotion.current
    Box(Modifier.padding(horizontal = 16.dp)) {
        if (!reduced) Canvas(Modifier.matchParentSize()) {
            width = size.width
            val p = (abs(x.value) / size.width).coerceIn(0f, 1f)
            if (p == 0f) return@Canvas
            val side = sign(x.value)
            for (i in 0 until 70) {
                // Fixed scatter from the index, so sparks do not flicker.
                val seed = (i * 0.618034f) % 1f
                val head = size.width / 2 + x.value - side * size.width / 2
                val spot = Offset(
                    head - side * seed * p * size.width * 0.6f,
                    size.height * ((i * 0.381966f) % 1f) + sin(seed * 30f + p * 12f) * 14.dp.toPx(),
                )
                drawCircle(color, (1f - seed) * 4.dp.toPx(), spot, (1f - seed) * (1f - p * 0.6f))
            }
        }
        Surface(
            Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    val p = x.value / width
                    translationX = x.value
                    rotationZ = if (reduced) 0f else p * 8f
                    alpha = (1f - abs(p)).coerceIn(0f, 1f)
                }
                .draggable(
                    orientation = Orientation.Horizontal,
                    state = rememberDraggableState { scope.launch { x.snapTo(x.value + it) } },
                    onDragStopped = { velocity ->
                        if (abs(x.value) > width * 0.3f || abs(velocity) > 1200f) {
                            val side = if (x.value != 0f) sign(x.value) else sign(velocity)
                            x.animateTo(side * width * 1.2f, Motion.smooth())
                            data.dismiss()
                        } else {
                            x.animateTo(0f, Motion.playful())
                        }
                    },
                ),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.inverseSurface,
            shadowElevation = 8.dp,
        ) {
            Row(Modifier.padding(start = 20.dp, end = 8.dp).heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(data.visuals.message, Modifier.weight(1f))
                data.visuals.actionLabel?.let {
                    TextButton(data::performAction) { Text(it, color = MaterialTheme.colorScheme.inversePrimary) }
                }
            }
        }
    }
}
