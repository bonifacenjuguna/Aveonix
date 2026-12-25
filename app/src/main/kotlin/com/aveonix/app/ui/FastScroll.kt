package com.aveonix.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** How far down a list is: items on screen, items in all, items above, and the padding under it. */
private class Reach(val seen: Float, val total: Int, val above: Float, val under: Int, val slack: Float = 4f)

/** A slim handle on the right edge: hold it and drag to fly through a long list. */
fun Modifier.fastScroll(state: LazyListState, clear: Dp = 0.dp): Modifier = fastScroll(
    state, clear, { state.isScrollInProgress },
    {
        val info = state.layoutInfo
        val first = info.visibleItemsInfo.firstOrNull()
        val part = if (first == null || first.size == 0) 0f else state.firstVisibleItemScrollOffset / first.size.toFloat()
        Reach(info.visibleItemsInfo.size.toFloat(), info.totalItemsCount, state.firstVisibleItemIndex + part, info.afterContentPadding)
    },
    { state.scrollToItem(it.toInt()) },
)

fun Modifier.fastScroll(state: LazyGridState, clear: Dp = 0.dp): Modifier = fastScroll(
    state, clear, { state.isScrollInProgress },
    {
        val info = state.layoutInfo
        val first = info.visibleItemsInfo.firstOrNull()
        val part = if (first == null || first.size.height == 0) 0f else state.firstVisibleItemScrollOffset / first.size.height.toFloat()
        Reach(info.visibleItemsInfo.size.toFloat(), info.totalItemsCount, state.firstVisibleItemIndex + part, info.afterContentPadding)
    },
    { state.scrollToItem(it.toInt()) },
)

/** The same handle for tall items such as document pages, where each drag step moves within a page. */
fun Modifier.pageScroll(state: LazyListState): Modifier = fastScroll(
    state, 0.dp, { state.isScrollInProgress },
    {
        val info = state.layoutInfo
        val items = info.visibleItemsInfo
        val each = if (items.isEmpty()) 0f else items.sumOf { it.size } / items.size.toFloat()
        val seen = if (each <= 0f) info.totalItemsCount.toFloat() else (info.viewportEndOffset - info.viewportStartOffset) / each
        val first = items.firstOrNull()
        val part = if (first == null || first.size == 0) 0f else state.firstVisibleItemScrollOffset / first.size.toFloat()
        Reach(seen, info.totalItemsCount, state.firstVisibleItemIndex + part, 0, 0.2f)
    },
    {
        val index = it.toInt()
        val size = state.layoutInfo.visibleItemsInfo.firstOrNull { item -> item.index == index }?.size ?: 0
        state.scrollToItem(index, ((it - index) * size).toInt())
    },
)

/** The handle for a page that scrolls by pixels, such as a web view. */
fun Modifier.pixelScroll(
    key: Any, moving: () -> Boolean, range: () -> Int, seen: () -> Int, at: () -> Int, jump: (Int) -> Unit,
): Modifier = fastScroll(
    key, 0.dp, moving,
    { Reach(seen().toFloat(), range(), at().toFloat(), 0, seen() * 0.2f) },
    { jump(it.toInt()) },
)

private fun Modifier.fastScroll(
    key: Any, clear: Dp, moving: () -> Boolean, read: () -> Reach, jump: suspend (Float) -> Unit,
): Modifier = composed {
    val shown = remember { Animatable(0f) }
    var held by remember { mutableStateOf(false) }
    var target by remember { mutableFloatStateOf(-1f) }
    val haptics = LocalHapticFeedback.current
    val floating by rememberUpdatedState(clear)
    val accent = accentBlue()
    val rest = MaterialTheme.colorScheme.onSurfaceVariant
    val active = moving()
    val latest by rememberUpdatedState(read)
    val go by rememberUpdatedState(jump)
    LaunchedEffect(active, held) {
        if (active || held) shown.animateTo(1f, tween(120))
        else {
            delay(1800)
            shown.animateTo(0f, tween(350))
        }
    }
    // Only the newest place matters while dragging.
    LaunchedEffect(target) { if (target >= 0f) go(target) }
    pointerInput(key) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val now = latest()
            if (shown.value < 0.3f || now.total <= now.seen + now.slack || down.position.x < size.width - 28.dp.toPx()) return@awaitEachGesture
            val top = 6.dp.toPx()
            val tall = 52.dp.toPx()
            val under = maxOf(now.under.toFloat(), floating.toPx())
            val run = size.height - under - top * 2 - tall
            val most = now.total - now.seen
            val y = top + run * (now.above / most).coerceIn(0f, 1f)
            if (run <= 0f || down.position.y < y - 12.dp.toPx() || down.position.y > y + tall + 12.dp.toPx()) return@awaitEachGesture
            down.consume()
            held = true
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            val grab = down.position.y - y
            try {
                while (true) {
                    val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
                    change.consume()
                    if (!change.pressed) break
                    target = ((change.position.y - grab - top) / run).coerceIn(0f, 1f) * most
                }
            } finally {
                held = false
                target = -1f
            }
        }
    }.drawWithContent {
        drawContent()
        val now = latest()
        val alpha = shown.value
        if (alpha <= 0f || now.total <= now.seen + now.slack) return@drawWithContent
        val top = 6.dp.toPx()
        val tall = 52.dp.toPx()
        val wide = (if (held) 9.dp else 5.dp).toPx()
        val run = size.height - maxOf(now.under.toFloat(), floating.toPx()) - top * 2 - tall
        if (run <= 0f) return@drawWithContent
        val y = top + run * (now.above / (now.total - now.seen)).coerceIn(0f, 1f)
        val x = size.width - wide - 3.dp.toPx()
        drawRoundRect(rest.copy(alpha = 0.14f * alpha), Offset(x, top), Size(wide, run + tall), CornerRadius(wide))
        drawRoundRect((if (held) accent else rest).copy(alpha = 0.85f * alpha), Offset(x, y), Size(wide, tall), CornerRadius(wide))
        for (i in -1..1) {
            val line = y + tall / 2 + i * 5.dp.toPx()
            drawLine(Color.White.copy(alpha = 0.8f * alpha), Offset(x + wide * 0.25f, line), Offset(x + wide * 0.75f, line), 1.dp.toPx())
        }
    }
}
