package com.aveonix.app.ui.actions

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.aveonix.app.ui.theme.LocalReducedMotion
import kotlin.math.abs
import kotlin.math.sign
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val STRIPS = 16

/** A message that simply appears, can be flicked off either side, and otherwise shreds away. */
@Composable
fun FlingToast(message: String, action: String?, onAction: () -> Unit, onGone: () -> Unit) {
    // Plain state: the finger writes it directly, so no late update can cancel the way back.
    var x by remember { mutableFloatStateOf(0f) }
    var held by remember { mutableStateOf(false) }
    val shred = remember { Animatable(0f) }
    var width by remember { mutableFloatStateOf(1f) }
    var leaving by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val reduced = LocalReducedMotion.current
    val gone by rememberUpdatedState(onGone)
    val layer = rememberGraphicsLayer()

    suspend fun tear() {
        if (leaving) return
        leaving = true
        try {
            if (!reduced) shred.animateTo(1f, tween(550, easing = LinearEasing))
        } finally {
            gone()
        }
    }
    // The countdown waits while a finger is on the message, then starts again.
    LaunchedEffect(held) {
        if (held) return@LaunchedEffect
        delay(if (action == null) 2500L else 6000L)
        tear()
    }

    Surface(
        Modifier
            .padding(horizontal = 24.dp)
            // As wide as its words; only a long message stretches.
            .widthIn(max = 480.dp)
            .graphicsLayer {
                width = size.width.coerceAtLeast(1f)
                translationX = x
            }
            .draggable(
                orientation = Orientation.Horizontal,
                enabled = !leaving,
                state = rememberDraggableState { x += it },
                onDragStarted = { held = true },
                onDragStopped = { velocity ->
                    if (abs(x) > width * 0.2f || abs(velocity) > 800f) {
                        leaving = true
                        val side = if (x != 0f) sign(x) else sign(velocity)
                        try {
                            animate(x, side * width * 1.3f, animationSpec = tween(160, easing = LinearEasing)) { value, _ -> x = value }
                        } finally {
                            gone()
                        }
                    } else {
                        held = false
                        animate(x, 0f, animationSpec = tween(120)) { value, _ -> x = value }
                    }
                },
            )
            .drawWithContent {
                layer.record { this@drawWithContent.drawContent() }
                val t = shred.value
                layer.alpha = 1f - t * t
                if (t == 0f) {
                    drawLayer(layer)
                } else {
                    // Cut into strips that curl and fall at slightly different speeds.
                    val strip = size.width / STRIPS
                    val spread = 3.dp.toPx()
                    val gap = 2.dp.toPx()
                    for (i in 0 until STRIPS) {
                        val seed = (i * 0.618034f) % 1f
                        val late = seed * 0.3f
                        val p = ((t - late) / (1f - late)).coerceIn(0f, 1f)
                        withTransform({
                            translate((i - STRIPS / 2) * p * spread, p * p * size.height * (1.2f + seed * 1.6f))
                            rotate((seed - 0.5f) * 60f * p, Offset(strip * (i + 0.5f), size.height / 2))
                            clipRect(strip * i, 0f, strip * (i + 1) - p * gap, size.height)
                        }) { drawLayer(layer) }
                    }
                }
            }
            .semantics { liveRegion = LiveRegionMode.Polite },
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.inverseSurface,
    ) {
        Row(Modifier.padding(start = 20.dp, end = 8.dp).heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(message, Modifier.weight(1f, fill = false).padding(vertical = 8.dp))
            if (action == null) Spacer(Modifier.width(12.dp))
            action?.let {
                TextButton({ onAction(); scope.launch { tear() } }, enabled = !leaving) {
                    Text(it, color = MaterialTheme.colorScheme.inversePrimary)
                }
            }
        }
    }
}
