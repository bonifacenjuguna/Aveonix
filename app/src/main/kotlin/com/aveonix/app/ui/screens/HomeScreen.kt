package com.aveonix.app.ui.screens

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import com.aveonix.app.AveonixViewModel
import com.aveonix.app.Category
import com.aveonix.app.R
import com.aveonix.app.data.Volume
import com.aveonix.app.ui.icons.Glyphs
import com.aveonix.app.ui.theme.LocalReducedMotion
import com.aveonix.app.ui.theme.Motion
import com.aveonix.app.ui.theme.kindTint
import com.aveonix.core.Format
import kotlin.math.*
import kotlinx.coroutines.launch

private const val TURN = 6.2831855f

/** A slow endless phase from 0 to a full turn, or still when motion is reduced. */
@Composable
private fun phase(millis: Int): State<Float> =
    if (LocalReducedMotion.current) {
        remember { mutableFloatStateOf(0f) }
    } else {
        rememberInfiniteTransition(label = "phase").animateFloat(
            0f, TURN, infiniteRepeatable(tween(millis, easing = LinearEasing)), label = "turn",
        )
    }

@Composable
fun HomeScreen(model: AveonixViewModel, onMenu: () -> Unit) {
    LaunchedEffect(model.volumes, model.revision) { model.countCategories() }
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        ScreenHeader(stringResource(R.string.home_title), onMenu)
        LazyColumn(contentPadding = ListPadding, verticalArrangement = Arrangement.spacedBy(14.dp)) {
            items(model.volumes, key = { it.path }) { volume ->
                MindOrb(volume) { model.browse(volume.path) }
            }
            items(Category.entries.chunked(3), key = { it.first().name }) { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach { category ->
                        Levitator(category, model.counts[category], Modifier.weight(1f)) {
                            model.openCategory(category)
                        }
                    }
                }
            }
        }
    }
}

/** Zero gravity: it hovers, casts its shadow upward, leans to your finger and folds into itself. */
@Composable
private fun Levitator(category: Category, count: Int?, modifier: Modifier, onOpen: () -> Unit) {
    val reduced = LocalReducedMotion.current
    val tint = kindTint(category.kind)
    val warp = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    var touch by remember { mutableStateOf(Offset.Zero) }
    val leanX by animateFloatAsState(touch.x, Motion.playful(), label = "x")
    val leanY by animateFloatAsState(touch.y, Motion.playful(), label = "y")
    var held by remember { mutableStateOf(false) }
    val lift by animateFloatAsState(if (held) 1f else 0f, Motion.playful(), label = "lift")
    fun open() {
        scope.launch {
            if (!reduced) warp.animateTo(1f, tween(420, easing = FastOutLinearInEasing))
            onOpen()
            warp.animateTo(0f, Motion.playful())
        }
    }
    val name = stringResource(category.title)
    Box(modifier.height(124.dp), contentAlignment = Alignment.Center) {
        // Shockwave rings and sparks, only while touched or opening.
        Canvas(Modifier.fillMaxSize()) {
            val p = maxOf(lift, warp.value).coerceIn(0f, 1f)
            if (p == 0f) return@Canvas
            for (k in 1..3) drawCircle(tint.copy(alpha = p / (k + 1)), size.width * (0.4f + 0.14f * k) * p, style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx()))
            for (i in 0 until 24) {
                val angle = i * TURN / 24 + warp.value * 3f
                val d = size.width * (0.55f + (i % 3) * 0.12f) * p
                drawCircle(tint, 3.dp.toPx() * p, center + Offset(cos(angle) * d, sin(angle) * d))
            }
        }
        Column(
            Modifier
                .fillMaxWidth()
                .height(100.dp)
                .graphicsLayer {
                    translationY = -12.dp.toPx() * lift
                    rotationX = -leanY * 45f
                    rotationY = leanX * 45f + warp.value * 360f
                    scaleX = 1f + 0.08f * lift - warp.value * 0.9f
                    scaleY = scaleX
                    cameraDistance = 10f * density
                }
                .clip(RoundedCornerShape(22.dp))
                .background(Brush.linearGradient(listOf(tint.copy(alpha = 0.34f), tint.copy(alpha = 0.08f))))
                .border(1.dp, Brush.sweepGradient(listOf(tint, Color.Transparent, tint)), RoundedCornerShape(22.dp))
                .pointerInput(Unit) {
                    detectTapGestures(
                        onPress = {
                            touch = Offset(it.x / size.width - 0.5f, it.y / size.height - 0.5f)
                            held = true
                            tryAwaitRelease()
                            held = false
                            touch = Offset.Zero
                        },
                        onTap = { open() },
                    )
                }
                .semantics(mergeDescendants = true) { onClick { open(); true } }
                .padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(Glyphs.of(category.kind), null, tint = tint, modifier = Modifier.size(28.dp))
            Text(name, style = MaterialTheme.typography.labelMedium, maxLines = 1)
            Text(count?.toString() ?: "", style = MaterialTheme.typography.labelSmall)
        }
    }
}

/** A rotating sphere of points; the lit share is the used share. Comets orbit it in 3D. */
@Composable
private fun MindOrb(volume: Volume, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val fill = remember(volume.path) { Animatable(0f) }
    LaunchedEffect(volume.usedFraction) { fill.animateTo(volume.usedFraction, Motion.smooth()) }
    val turn = phase(26000)
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(230.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val r = size.minDimension * 0.36f
                val t = turn.value
                drawCircle(Brush.radialGradient(listOf(colors.primary.copy(alpha = 0.4f), Color.Transparent), center, r * 1.35f), r * 1.35f)
                val n = 420
                drawCircle(colors.primary.copy(alpha = 0.3f), r * 1.04f, style = androidx.compose.ui.graphics.drawscope.Stroke(1.5.dp.toPx()))
                for (i in 0 until n) {
                    val y = 1f - 2f * (i + 0.5f) / n
                    val ring = sqrt(1f - y * y)
                    val a = i * 2.39996f + t
                    // A ripple runs over the surface, like something thinking.
                    val pulse = 1f + 0.35f * sin(y * 7f + t * 6f)
                    val z = sin(a) * ring
                    val depth = (z + 1f) / 2f
                    val lit = (1f - y) / 2f >= 1f - fill.value
                    drawCircle(
                        if (lit) colors.primary else colors.onSurfaceVariant,
                        ((0.8f + 1.8f * depth) * pulse).dp.toPx(),
                        center + Offset(cos(a) * ring, -y) * r,
                        (0.15f + 0.85f * depth) * if (lit) 1f else 0.5f,
                    )
                }
                listOf(colors.primary, colors.tertiary, colors.onSurface).forEachIndexed { k, color ->
                    val tilt = k * 2.1f + 0.5f
                    for (j in 0..24) {
                        val a = t * (k + 2) + k * 2f - j * 0.07f
                        val x = cos(a) * r * 1.3f
                        val flat = sin(a) * r * 0.45f
                        val at = center + Offset(x * cos(tilt) - flat * sin(tilt), x * sin(tilt) + flat * cos(tilt))
                        drawCircle(color, (3.2f - j * 0.11f).dp.toPx(), at, 1f - j / 25f)
                    }
                }
            }
            Surface(shape = RoundedCornerShape(50), color = colors.surface.copy(alpha = 0.82f)) {
                Text(
                    stringResource(R.string.storage_used, (fill.value * 100).roundToInt()),
                    Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.titleLarge,
                )
            }
        }
        Text(stringResource(if (volume.removable) R.string.storage_removable else R.string.storage_internal), color = colors.primary)
        Text(stringResource(R.string.storage_free, Format.size(volume.free), Format.size(volume.total)), style = MaterialTheme.typography.bodySmall)
    }
}
