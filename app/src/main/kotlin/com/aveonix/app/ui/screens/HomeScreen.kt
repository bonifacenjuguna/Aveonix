@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.aveonix.app.ui.screens

import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.offset
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.floor
import kotlin.math.sign
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import kotlin.math.abs
import androidx.compose.ui.zIndex
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.onClick
import androidx.compose.foundation.shape.*
import androidx.compose.ui.draw.*
import com.aveonix.app.ui.shell.Dock
import com.aveonix.app.ui.shell.DockItem
import com.aveonix.app.Tab
import androidx.compose.ui.graphics.graphicsLayer
import android.text.format.Formatter
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aveonix.app.AveonixViewModel
import com.aveonix.app.Category
import com.aveonix.app.R
import com.aveonix.app.ui.icons.Glyphs
import com.aveonix.core.FileKind

@Composable
fun HomeScreen(model: AveonixViewModel, onMenu: () -> Unit) {
    LaunchedEffect(model.volumes, model.revision) { model.countCategories() }
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        // Search sits where the name was, with the menu inside its left end.
        Surface(onClick = model::openSearch, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), shape = CircleShape, color = colors.surfaceContainerLow) {
            Row(Modifier.height(56.dp).padding(start = 4.dp, end = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                androidx.compose.material3.IconButton(onClick = onMenu) { Icon(Glyphs.Menu, stringResource(R.string.open_menu), tint = colors.primary) }
                Text(stringResource(R.string.search_files), Modifier.weight(1f).padding(start = 8.dp), color = colors.onSurfaceVariant, maxLines = 1)
                Icon(Glyphs.Search, null, tint = colors.primary)
            }
        }
        val top: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit = {
        if (model.hasAccess == false) AccessBeacon(com.aveonix.app.ui.rememberAccessRequest(model), Modifier.height(232.dp))
        else Row(Modifier.fillMaxWidth().height(272.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            StorageRing(model)
            Column(Modifier.weight(1f).padding(start = 8.dp)) {
                Text(stringResource(R.string.recent), style = MaterialTheme.typography.labelLarge, color = colors.onSurfaceVariant)
                RecentDeck(model, Modifier.height(244.dp).fillMaxWidth())
            }
        }
        Preview(model)
        }
        val tiles: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit = {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), Arrangement.spacedBy(8.dp)) {
            val first = listOf(FileKind.IMAGE, FileKind.AUDIO, FileKind.DOCUMENT, FileKind.VIDEO).map { kind ->
                Category.entries.first { it.kind == kind && it != Category.DOWNLOADS }
            }
            (first + (Category.entries - first.toSet())).chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    pair.forEach { c ->
                        Row(
                            Modifier.weight(1f).height(if (model.volumes.any { it.removable }) 58.dp else 72.dp).clip(RoundedCornerShape(20.dp))
                                .background(colors.surfaceContainerLow)
                                .tapOnly { model.openCategory(c) }
                                .padding(start = 18.dp, end = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(if (c == Category.DOWNLOADS) Glyphs.Download else Glyphs.of(c.kind), null, tint = colors.primary)
                            Column(Modifier.padding(start = 18.dp)) {
                                Text(stringResource(c.title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                val bytes = if (c == Category.APPS) model.appBytes else model.sizes[c].takeIf { model.hasAccess == true }
                                Text(bytes?.let { Formatter.formatFileSize(context, it) } ?: "", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium, color = colors.onSurfaceVariant, maxLines = 1)
                            }
                        }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
            DeviceCards(model)
        }
        }
        val screen = androidx.compose.ui.platform.LocalConfiguration.current
        if (screen.screenWidthDp >= 600 || screen.screenWidthDp > screen.screenHeightDp) {
            Row(Modifier.weight(1f)) {
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), content = top)
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), content = tiles)
            }
        } else {
            top()
            tiles()
            Spacer(Modifier.weight(1f))
        }
        Dock(wrap = true, modifier = Modifier.align(Alignment.CenterHorizontally), items = listOf(
            DockItem(Glyphs.Browse, R.string.tab_browse) { model.select(Tab.BROWSE) },
            DockItem(Glyphs.Star, R.string.starred, click = model::openFavorites),
            DockItem(Glyphs.Lock, R.string.vault) { if (!model.needsAccess()) model.vaultPage = com.aveonix.app.VaultPage.OPEN },
            DockItem(Glyphs.Tools, R.string.tab_tools) { model.select(Tab.TOOLS) },
        ))
    }
}

/** The water's surface across the round window, closed along its foot. */
private fun DrawScope.water(level: Float, radius: Float, phase: Float) = Path().apply {
    moveTo(center.x - radius, center.y + radius)
    for (step in 0..24) {
        val part = step / 24f
        lineTo(center.x - radius + radius * 2 * part, level + sin(part * 6.6f + phase) * 4.dp.toPx())
    }
    lineTo(center.x + radius, center.y + radius)
    close()
}

/** Storage as an orbit: coloured arcs for what fills the phone, liquid inside, open at the foot. */
@Composable
private fun StorageRing(model: AveonixViewModel) {
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val volume = model.volumes.firstOrNull() ?: return
    val total = remember(volume.path) { java.io.File(volume.path).totalSpace.coerceAtLeast(1L) }
    val used = (1f - volume.free.toFloat() / total).coerceIn(0f, 1f)
    val still = com.aveonix.app.ui.theme.LocalReducedMotion.current
    val tints = listOf(Color(0xFF4F8CFF), Color(0xFFA855F7), Color(0xFFEC4899), Color(0xFFF59E0B), Color(0xFF10B981), Color(0xFF22D3EE), Color(0xFFF43F5E))
    // Downloads is left out: its files are already counted by their kind.
    val parts = Category.entries.filter { it != Category.DOWNLOADS }
        .mapNotNull { c -> (if (c == Category.APPS) model.appBytes else model.sizes[c])?.takeIf { it > 0 }?.let { c to it } }
        .sortedByDescending { it.second }.take(tints.size)

    val rise = remember { Animatable(0f) }
    LaunchedEffect(used) { rise.animateTo(1f, tween(if (still) 0 else 1400, easing = FastOutSlowInEasing)) }
    var clock by remember { mutableFloatStateOf(0f) } // seconds; read only while drawing
    LaunchedEffect(still) {
        if (!still) { val from = withFrameNanos { it } - (clock * 1e9f).toLong(); while (true) withFrameNanos { clock = (it - from) / 1e9f } }
    }
    var shown by remember { mutableIntStateOf(0) } // 0 is free space, then each large category in turn
    LaunchedEffect(parts.size) { while (true) { delay(3200); shown = (shown + 1) % (minOf(parts.size, 3) + 1) } }
    val lit = (shown - 1).coerceAtMost(parts.lastIndex)

    // The app's own dark for the water; true black once the theme is already dark.
    val dark = colors.background.luminance() < 0.5f
    val ink = if (dark) Color.Black else Color(0xFF1E1F28)
    val air = if (dark) colors.surfaceContainerHighest else colors.surfaceContainerLowest

    Column(Modifier.zIndex(1f).width(140.dp).background(colors.background, RoundedCornerShape(28.dp)).clip(RoundedCornerShape(28.dp)).tapOnly { model.select(Tab.STORAGE) }.padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(140.dp), Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val line = 4.dp.toPx()
                val edge = 9.dp.toPx()
                val box = Size(size.width - edge * 2, size.height - edge * 2)
                val corner = Offset(edge, edge)
                fun arc(color: Color, from: Float, sweep: Float, thick: Float) =
                    drawArc(color, from, sweep, false, corner, box, style = Stroke(thick, cap = StrokeCap.Round))
                arc(colors.onSurface.copy(alpha = 0.10f), 120f, 300f, line)
                arc(colors.onSurface.copy(alpha = 0.35f), 120f, 300f * used * rise.value, line) // system and the rest
                var from = 120f
                parts.forEachIndexed { n, part ->
                    val sweep = 300f * (part.second.toFloat() / total) * rise.value
                    if (sweep > 4f) arc(tints[n], from + 2f, sweep - 4f, if (n == lit) line * 1.35f else line)
                    from += sweep
                }
                // The liquid: two waves at different speeds inside a round window.
                val radius = size.width / 2 - 21.dp.toPx()
                val window = Path().apply { addOval(androidx.compose.ui.geometry.Rect(center, radius)) }
                drawCircle(air, radius)
                clipPath(window) {
                    val level = center.y + radius - radius * 2 * used * rise.value
                    drawPath(water(level, radius, clock * 1.3f), ink, alpha = 0.45f)
                    val front = water(level, radius, clock * -2.1f)
                    drawPath(front, ink)
                    // A thin lit edge, so black water still shows on a black screen.
                    drawPath(front, Color.White.copy(alpha = 0.22f), style = Stroke(1.dp.toPx()))
                }
            }
            // No backing card: the figures are dark over air and turn white where the water covers them.
            val figure = (used * 100 * rise.value).toInt()
            val figures: @Composable (Color, Color) -> Unit = { paint, glow ->
                val soft = androidx.compose.ui.graphics.Shadow(glow, Offset(0f, 2f), 14f)
                Box(Modifier.fillMaxSize(), Alignment.Center) {
                    Text("$figure", color = paint, style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Black, shadow = soft))
                    Text("%", Modifier.offset(x = if (figure >= 100) 43.dp else 31.dp, y = (-7).dp), color = paint, style = MaterialTheme.typography.titleSmall.copy(shadow = soft))
                    Text("USED", Modifier.offset(y = 27.dp), color = paint, style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 3.sp, shadow = soft))
                }
            }
            figures(colors.onSurface, air)
            Box(
                Modifier.fillMaxSize().drawWithContent {
                    val radius = size.width / 2 - 21.dp.toPx()
                    val level = center.y + radius - radius * 2 * used * rise.value
                    clipPath(water(level, radius, clock * -2.1f)) { this@drawWithContent.drawContent() }
                },
            ) { figures(Color.White, Color.Black) }
            // The phone's full size rests in the opening at the foot of the dial.
            Text(
                Formatter.formatShortFileSize(context, total),
                Modifier.align(Alignment.BottomCenter).background(colors.surfaceContainerLow, CircleShape).padding(horizontal = 9.dp, vertical = 2.dp),
                style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = colors.onSurfaceVariant,
            )
        }
        // One headline at a time, matched to the arc it describes.
        Crossfade(lit, Modifier.padding(top = 8.dp).height(52.dp).fillMaxWidth(), label = "fact") { n ->
            val part = parts.getOrNull(n)
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(Formatter.formatShortFileSize(context, part?.second ?: volume.free), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(8.dp).background(if (part == null) colors.onSurface.copy(alpha = 0.25f) else tints[n], CircleShape))
                    Text(
                        if (part == null) "Free" else stringResource(part.first.title),
                        Modifier.padding(start = 6.dp), style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant, maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyDeck(modifier: Modifier) {
    Box(modifier) {
        for (back in 2 downTo 0) Box(
            Modifier.fillMaxSize().padding(start = 4.dp, end = 30.dp, top = 12.dp, bottom = 14.dp)
                .graphicsLayer {
                    translationX = back * 13.dp.toPx()
                    rotationZ = back * 5f
                    scaleX = 1f - 0.05f * back
                    scaleY = scaleX
                    alpha = 1f - 0.18f * back
                }
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0xFF17181C)),
            Alignment.Center,
        ) { Icon(Glyphs.Image, null, Modifier.size(40.dp), tint = Color.White.copy(alpha = 0.4f)) }
    }
}

/** Recent pictures and videos as a deck. One number, how far through it we are, drives every card. */
@Composable
private fun RecentDeck(model: AveonixViewModel, modifier: Modifier) {
    val media = model.latest.entries.filter { it.key.kind == FileKind.IMAGE || it.key.kind == FileKind.VIDEO }
        .flatMap { it.value }.distinctBy { it.path }.sortedByDescending { it.modified }.take(14)
    if (media.isEmpty()) {
        // Very first scan: empty picture cards hold the place.
        if (model.counts.isEmpty() && model.hasAccess != false) EmptyDeck(modifier)
        return
    }
    val turn = remember { Animatable(0f) }
    val top by remember { derivedStateOf { floor(turn.value).toInt() } }
    var side by remember { mutableFloatStateOf(1f) } // which way the leaving card goes
    var held by remember { mutableStateOf(false) }
    var pulled by remember { mutableFloatStateOf(0f) }
    var base by remember { mutableFloatStateOf(0f) }
    var goal by remember { mutableFloatStateOf(0f) }
    var releases by remember { mutableIntStateOf(0) }
    var width by remember { mutableFloatStateOf(1f) }
    val scope = rememberCoroutineScope()
    val still = com.aveonix.app.ui.theme.LocalReducedMotion.current
    LaunchedEffect(held, releases, still, media.size > 1) {
        if (held) return@LaunchedEffect
        // Finish the throw, or spring home.
        turn.animateTo(goal, com.aveonix.app.ui.theme.Motion.smooth())
        if (!still && media.size > 1) while (true) {
            delay(1800)
            side = 1f
            goal = floor(turn.value) + 1f
            turn.animateTo(goal, tween(620, easing = FastOutSlowInEasing))
        }
    }
    Box(
        modifier.onSizeChanged { width = it.width.toFloat().coerceAtLeast(1f) }.draggable(
            rememberDraggableState { amount ->
                pulled = (pulled + amount).coerceIn(-width, width)
                if (pulled != 0f) side = sign(pulled)
                val to = base + abs(pulled) / width
                scope.launch(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) { turn.snapTo(to) }
            },
            Orientation.Horizontal,
            enabled = media.size > 1,
            onDragStarted = {
                held = true
                turn.stop()
                base = floor(turn.value)
                pulled = (turn.value - base) * width * side
            },
            onDragStopped = { speed ->
                val go = abs(pulled) > width * 0.22f || speed * side > 700f
                goal = if (go) base + 1f else base
                held = false
                releases++
            },
        ),
    ) {
        // Furthest first. The fourth card is invisible, so its picture is ready before it is needed.
        for (card in top + 3 downTo top) {
            val entry = media[card % media.size]
            key(card) {
                Box(
                    Modifier.fillMaxSize().padding(start = 4.dp, end = 30.dp, top = 12.dp, bottom = 14.dp)
                        .graphicsLayer {
                            val d = card - turn.value // below zero is leaving, above is waiting
                            val back = d.coerceAtLeast(0f)
                            val gone = (-d).coerceIn(0f, 1f)
                            translationX = back * 13.dp.toPx() + gone * side * size.width * 0.8f
                            rotationZ = back * 5f + gone * side * 16f
                            scaleX = 1f - 0.05f * back
                            scaleY = scaleX
                            alpha = if (d < 0f) (1f - gone * 1.25f).coerceAtLeast(0f) else if (d <= 2f) 1f - 0.18f * d else 0.64f * (3f - d).coerceAtLeast(0f)
                        }
                        .clip(RoundedCornerShape(24.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .then(if (card == top) Modifier.tapOnly {
                            val same = media.filter { it.kind == entry.kind }
                            model.preview = same to same.indexOf(entry)
                        } else Modifier),
                ) { Thumb(entry, Modifier.fillMaxSize(), 640) }
            }
        }
    }
}

/** Opens only on a quick, still tap: holding or dragging does nothing. */
@Composable
private fun Modifier.tapOnly(action: () -> Unit): Modifier {
    val click by rememberUpdatedState(action)
    return semantics { onClick { click(); true } }.pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            while (true) {
                val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                if (change.isConsumed ||
                    (change.position - down.position).getDistance() > viewConfiguration.touchSlop ||
                    change.uptimeMillis - down.uptimeMillis >= viewConfiguration.longPressTimeoutMillis
                ) break
                if (!change.pressed) {
                    click()
                    break
                }
            }
        }
    }
}
