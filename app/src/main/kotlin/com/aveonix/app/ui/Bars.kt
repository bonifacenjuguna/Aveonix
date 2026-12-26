package com.aveonix.app.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

/** Tap or drag sideways. An upright drag is left alone, so lists holding a bar still scroll. */
private fun Modifier.sliding(
    enabled: Boolean, range: ClosedFloatingPointRange<Float>,
    change: State<(Float) -> Unit>, done: State<() -> Unit>, held: MutableState<Boolean>,
) = pointerInput(enabled, range) {
    if (!enabled) return@pointerInput
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        fun put(x: Float) {
            val part = (x / size.width).coerceIn(0f, 1f)
            change.value(range.start + part * (range.endInclusive - range.start))
        }
        var dragging = false
        try {
            while (true) {
                val event = awaitPointerEvent()
                val finger = event.changes.firstOrNull { it.id == down.id } ?: break
                if (!dragging) {
                    if (finger.isConsumed) break
                    val moved = finger.position - down.position
                    if (!finger.pressed) {
                        put(finger.position.x)
                        done.value()
                        break
                    }
                    if (abs(moved.y) > viewConfiguration.touchSlop && abs(moved.y) > abs(moved.x)) break
                    if (abs(moved.x) > viewConfiguration.touchSlop / 2) {
                        dragging = true
                        held.value = true
                    }
                }
                if (dragging) {
                    finger.consume()
                    if (!finger.pressed) break
                    put(finger.position.x)
                }
            }
        } finally {
            if (dragging) done.value()
            held.value = false
        }
    }
}

private fun Modifier.asSlider(
    value: Float, range: ClosedFloatingPointRange<Float>, change: (Float) -> Unit, done: () -> Unit,
) = semantics {
    progressBarRangeInfo = ProgressBarRangeInfo(value, range)
    setProgress { change(it.coerceIn(range.start, range.endInclusive)); done(); true }
}

/** The players' bar: a hair line that swells under the finger, with a round glowing knob. */
@Composable
fun SeekBar(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    onValueChangeFinished: () -> Unit = {},
    ink: Color = MaterialTheme.colorScheme.onSurface,
    enabled: Boolean = true,
) {
    val held = remember { mutableStateOf(false) }
    val change = rememberUpdatedState(onValueChange)
    val done = rememberUpdatedState(onValueChangeFinished)
    val thick by animateDpAsState(if (held.value) 6.dp else 3.dp, label = "thick")
    val knob by animateDpAsState(if (held.value) 9.dp else 6.dp, label = "knob")
    val part = ((value - valueRange.start) / (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.0001f)).coerceIn(0f, 1f)
    Canvas(
        modifier.fillMaxWidth().height(28.dp).alpha(if (enabled) 1f else 0.4f)
            .asSlider(value, valueRange, onValueChange, onValueChangeFinished)
            .sliding(enabled, valueRange, change, done, held),
    ) {
        val line = thick.toPx()
        val y = center.y - line / 2
        val at = size.width * part
        drawRoundRect(ink.copy(alpha = 0.22f), Offset(0f, y), Size(size.width, line), CornerRadius(line))
        drawRoundRect(ink, Offset(0f, y), Size(at, line), CornerRadius(line))
        // A round knob: 12 dp at rest, 18 dp under the finger, never hanging off an end.
        val radius = knob.toPx()
        val spot = Offset(at.coerceIn(radius, maxOf(radius, size.width - radius)), center.y)
        drawCircle(ink.copy(alpha = 0.18f), radius + 3.dp.toPx(), spot)
        drawCircle(ink, radius, spot)
    }
}

/** Percent of the way along; ranges that cross zero are read from the middle, so they can be negative. */
fun percentOf(value: Float, range: ClosedFloatingPointRange<Float>): Int =
    if (range.start < 0f) (value / range.endInclusive * 100).roundToInt()
    else ((value - range.start) / (range.endInclusive - range.start) * 100).roundToInt()

/** The editors' bar: a ruler of fine ticks, lit from zero to the value, with the percentage beside it. */
@Composable
fun RulerBar(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    onValueChangeFinished: () -> Unit = {},
    ink: Color = MaterialTheme.colorScheme.onSurface,
    enabled: Boolean = true,
) {
    val held = remember { mutableStateOf(false) }
    val change = rememberUpdatedState(onValueChange)
    val done = rememberUpdatedState(onValueChangeFinished)
    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.0001f)
    fun place(v: Float) = ((v - valueRange.start) / span).coerceIn(0f, 1f)
    val part = place(value)
    val zero = place(0f)
    Row(modifier.alpha(if (enabled) 1f else 0.4f), verticalAlignment = Alignment.CenterVertically) {
        Canvas(
            Modifier.weight(1f).height(28.dp)
                .asSlider(value, valueRange, onValueChange, onValueChangeFinished)
                .sliding(enabled, valueRange, change, done, held),
        ) {
            val ticks = 40
            for (i in 0..ticks) {
                val f = i / ticks.toFloat()
                val lit = f in minOf(zero, part)..maxOf(zero, part)
                val tall = (if (i % 10 == 0) 13.dp else 8.dp).toPx()
                drawLine(
                    ink.copy(alpha = if (lit) 1f else 0.25f),
                    Offset(size.width * f, center.y - tall / 2), Offset(size.width * f, center.y + tall / 2), 1.5.dp.toPx(),
                )
            }
            val x = size.width * part
            val tall = (if (held.value) 22.dp else 18.dp).toPx()
            drawLine(Color(0xFF6EA8FF), Offset(x, center.y - tall / 2), Offset(x, center.y + tall / 2), 2.5.dp.toPx())
        }
        Text(
            "${percentOf(value, valueRange)}%", Modifier.width(48.dp), color = ink, textAlign = TextAlign.End,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
        )
    }
}

/** For a search field that has just been opened: take the cursor and raise the keyboard. */
fun Modifier.autoFocus(): Modifier = composed {
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) {
        // One beat, so the field is on screen before it is asked.
        delay(120)
        runCatching { focus.requestFocus() }
        keyboard?.show()
    }
    focusRequester(focus)
}
