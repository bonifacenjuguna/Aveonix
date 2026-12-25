package com.aveonix.app.ui.video

import androidx.compose.ui.unit.dp
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

/** Which third of the screen a tap landed in. */
enum class Zone { LEFT, MIDDLE, RIGHT }

class VideoTouch(
    val tap: () -> Unit,
    val doubleTap: (Zone) -> Unit,
    val hold: (Boolean) -> Unit,
    /** Fraction of the width moved so far. */
    val scrub: (Float) -> Unit,
    val scrubEnd: () -> Unit,
    /** Change as a fraction of the height; true for the left half. */
    val vertical: (Float, Boolean) -> Unit,
    val pinch: (Float, Offset) -> Unit,
)

private class Taps {
    var at = 0L
    var zone = Zone.MIDDLE
    var pending: Job? = null
}

/** One detector for everything, so gestures can never fight each other. */
@Composable
fun Modifier.videoGestures(touch: VideoTouch): Modifier {
    val latest = rememberUpdatedState(touch)
    val scope = rememberCoroutineScope()
    val taps = remember { Taps() }
    return pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown()
            // 0 still, 1 tap, 2 drag, 3 pinch
            var kind = 0
            var moved = Offset.Zero
            withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                while (kind == 0) {
                    val event = awaitPointerEvent()
                    val finger = event.changes.firstOrNull { it.id == down.id }
                    if (event.changes.count { it.pressed } > 1) kind = 3
                    else if (finger == null || !finger.pressed) kind = 1
                    else {
                        moved = finger.position - down.position
                        if (moved.getDistance() > viewConfiguration.touchSlop) kind = 2
                    }
                }
            }
            when (kind) {
                0 -> {
                    latest.value.hold(true)
                    try {
                        do {
                            val event = awaitPointerEvent()
                            event.changes.forEach { it.consume() }
                        } while (event.changes.any { it.pressed })
                    } finally {
                        latest.value.hold(false)
                    }
                }
                1 -> {
                    val zone = when {
                        down.position.x < size.width / 3f -> Zone.LEFT
                        down.position.x > size.width * 2 / 3f -> Zone.RIGHT
                        else -> Zone.MIDDLE
                    }
                    val now = down.uptimeMillis
                    if (now - taps.at < 320 && zone == taps.zone) {
                        taps.pending?.cancel()
                        latest.value.doubleTap(zone)
                    } else {
                        taps.pending = scope.launch {
                            delay(300)
                            latest.value.tap()
                        }
                    }
                    taps.at = now
                    taps.zone = zone
                }
                2 -> {
                    // Swipes from the very edge belong to Android.
                    if (down.position.y < size.height * 0.08f || down.position.y > size.height * 0.94f) return@awaitEachGesture
                    val sideways = abs(moved.x) > abs(moved.y)
                    // Light and volume only answer near the sides, to a clearly upright swipe.
                    val edgeSide = down.position.x < size.width * 0.4f || down.position.x > size.width * 0.6f
                    val upright = edgeSide && abs(moved.y) > abs(moved.x) * 1.3f
                    var pulled = 0f
                    val left = down.position.x < size.width / 2
                    var total = 0f
                    while (true) {
                        val event = awaitPointerEvent()
                        val finger = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!finger.pressed) break
                        val step = finger.positionChange()
                        if (sideways) {
                            total += step.x
                            latest.value.scrub(total / size.width)
                        } else if (upright) {
                            pulled += abs(step.y)
                            if (pulled > 12.dp.toPx()) latest.value.vertical(-step.y / size.height * 0.9f, left)
                        }
                        finger.consume()
                    }
                    if (sideways) latest.value.scrubEnd()
                }
                else -> do {
                    val event = awaitPointerEvent()
                    latest.value.pinch(event.calculateZoom(), event.calculatePan())
                    event.changes.forEach { it.consume() }
                } while (event.changes.any { it.pressed })
            }
        }
    }
}
