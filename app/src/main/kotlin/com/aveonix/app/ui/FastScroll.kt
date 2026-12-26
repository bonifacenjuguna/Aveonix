package com.aveonix.app.ui

import androidx.compose.ui.graphics.StrokeCap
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
import androidx.compose.ui.graphics.Path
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
private class Reach(val seen: Float, val total: Int, val above: Float, val under: Int, val slack: Float = 4f, val ended: Boolean = false)

/** Asked of a list when the handle is at the very bottom. */
private const val END = Float.MAX_VALUE

/** A slim handle on the right edge: hold it and drag to fly through a long list. */
fun Modifier.fastScroll(state: LazyListState, clear: Dp = 0.dp): Modifier = fastScroll(
    state, clear, { state.isScrollInProgress },
    {
        val info = state.layoutInfo
        val first = info.visibleItemsInfo.firstOrNull()
        val part = if (first == null || first.size == 0) 0f else state.firstVisibleItemScrollOffset / first.size.toFloat()
        Reach(info.visibleItemsInfo.size.toFloat(), info.totalItemsCount, state.firstVisibleItemIndex + part, info.afterContentPadding, ended = !state.canScrollForward)
    },
    // Past the last item the list stops itself, with that item fully in view.
    { if (it == END) state.scrollToItem((state.layoutInfo.totalItemsCount - 1).coerceAtLeast(0), 100_000) else state.scrollToItem(it.toInt()) },
)

fun Modifier.fastScroll(state: LazyGridState, clear: Dp = 0.dp): Modifier = fastScroll(
    state, clear, { state.isScrollInProgress },
    {
        val info = state.layoutInfo
        val first = info.visibleItemsInfo.firstOrNull()
        val part = if (first == null || first.size.height == 0) 0f else state.firstVisibleItemScrollOffset / first.size.height.toFloat()
        Reach(info.visibleItemsInfo.size.toFloat(), info.totalItemsCount, state.firstVisibleItemIndex + part, info.afterContentPadding, ended = !state.canScrollForward)
    },
    { if (it == END) state.scrollToItem((state.layoutInfo.totalItemsCount - 1).coerceAtLeast(0), 100_000) else state.scrollToItem(it.toInt()) },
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
        Reach(seen, info.totalItemsCount, state.firstVisibleItemIndex + part, 0, 0.2f, !state.canScrollForward)
    },
    {
        if (it == END) state.scrollToItem((state.layoutInfo.totalItemsCount - 1).coerceAtLeast(0), 100_000)
        else {
            val index = it.toInt()
            val size = state.layoutInfo.visibleItemsInfo.firstOrNull { item -> item.index == index }?.size ?: 0
            state.scrollToItem(index, ((it - index) * size).toInt())
        }
    },
)

/** The handle for a page that scrolls by pixels, such as a web view. */
fun Modifier.pixelScroll(
    key: Any, moving: () -> Boolean, range: () -> Int, seen: () -> Int, at: () -> Int, jump: (Int) -> Unit,
): Modifier = fastScroll(
    key, 0.dp, moving,
    { Reach(seen().toFloat(), range(), at().toFloat(), 0, seen() * 0.2f) },
    { jump(if (it == END) (range() - seen()).coerceAtLeast(0) else it.toInt()) },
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
    val face = MaterialTheme.colorScheme.surfaceContainerHighest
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
            if (shown.value < 0.3f || now.total <= now.seen + now.slack || down.position.x < size.width - 40.dp.toPx()) return@awaitEachGesture
            val top = 6.dp.toPx()
            val tall = 52.dp.toPx()
            val under = maxOf(now.under.toFloat(), floating.toPx())
            val run = size.height - under - top * 2 - tall
            val most = now.total - now.seen
            val y = top + run * if (now.ended) 1f else (now.above / most).coerceIn(0f, 1f)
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
                    val at = ((change.position.y - grab - top) / run).coerceIn(0f, 1f)
                    target = if (at >= 0.995f) END else at * most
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
        val wide = (if (held) 34.dp else 26.dp).toPx()
        val run = size.height - maxOf(now.under.toFloat(), floating.toPx()) - top * 2 - tall
        if (run <= 0f) return@drawWithContent
        val y = top + run * if (now.ended) 1f else (now.above / (now.total - now.seen)).coerceIn(0f, 1f)
        // A smooth swell out of the screen edge, with a pair of chevrons and nothing between.
        val x = size.width - wide
        val edge = size.width
        val flare = 14.dp.toPx()
        val swell = Path().apply {
            moveTo(edge, y - flare)
            cubicTo(edge, y + flare * 0.4f, x, y, x, y + tall / 2)
            cubicTo(x, y + tall, edge, y + tall - flare * 0.4f, edge, y + tall + flare)
            close()
        }
        drawPath(swell, if (held) accent else face, alpha)
        val ink = if (held) Color.White else rest
        val mid = x + wide * 0.55f
        val arm = 4.5.dp.toPx()
        val line = 2.dp.toPx()
        for (way in listOf(-1f, 1f)) {
            val tip = y + tall / 2 + way * 11.dp.toPx()
            val foot = tip - way * arm
            drawLine(ink, Offset(mid - arm, foot), Offset(mid, tip), line, StrokeCap.Round, alpha = alpha)
            drawLine(ink, Offset(mid, tip), Offset(mid + arm, foot), line, StrokeCap.Round, alpha = alpha)
        }
    }
}
