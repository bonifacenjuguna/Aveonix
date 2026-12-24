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
    val float = phase(7000)
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        ScreenHeader(stringResource(R.string.home_title), onMenu)
        LazyColumn(contentPadding = ListPadding, verticalArrangement = Arrangement.spacedBy(14.dp)) {
            items(model.volumes, key = { it.path }) { volume ->
                MindOrb(volume) { model.browse(volume.path) }
            }
            items(Category.entries.chunked(3), key = { it.first().name }) { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach { category ->
                        Levitator(category, model.counts[category], float, Modifier.weight(1f)) {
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
private fun Levitator(category: Category, count: Int?, float: State<Float>, modifier: Modifier, onOpen: () -> Unit) {
    val reduced = LocalReducedMotion.current
    val tint = kindTint(category.kind)
    val warp = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    var touch by remember { mutableStateOf(Offset.Zero) }
    val leanX by animateFloatAsState(touch.x, Motion.playful(), label = "x")
    val leanY by animateFloatAsState(touch.y, Motion.playful(), label = "y")
    val offset = category.ordinal * 1.7f
    fun open() {
        scope.launch {
            if (!reduced) warp.animateTo(1f, tween(420, easing = FastOutLinearInEasing))
            onOpen()
            warp.animateTo(0f, Motion.playful())
        }
    }
    val name = stringResource(category.title)
    Box(modifier.height(124.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val lift = sin(float.value + offset)
            val w = size.width * (0.55f + 0.15f * lift)
            drawOval(
                Brush.radialGradient(listOf(tint.copy(alpha = 0.5f), Color.Transparent), Offset(size.width / 2, 8.dp.toPx()), w / 2),
                Offset((size.width - w) / 2, 2.dp.toPx()),
                androidx.compose.ui.geometry.Size(w, 12.dp.toPx()),
            )
        }
        Column(
            Modifier
                .fillMaxWidth()
                .height(100.dp)
                .graphicsLayer {
                    val wave = float.value + offset
                    translationY = sin(wave) * 7.dp.toPx()
                    rotationZ = cos(wave) * 2.5f
                    rotationX = -leanY * 25f + sin(wave) * 6f
                    rotationY = leanX * 25f + warp.value * 360f
                    scaleX = 1f - warp.value * 0.9f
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
                            tryAwaitRelease()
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
                for (i in 0 until n) {
                    val y = 1f - 2f * (i + 0.5f) / n
                    val ring = sqrt(1f - y * y)
                    val a = i * 2.39996f + t
                    // A ripple runs over the surface, like something thinking.
                    val swell = 1f + 0.07f * sin(y * 7f + t * 6f)
                    val z = sin(a) * ring
                    val depth = (z + 1f) / 2f
                    val lit = (1f - y) / 2f >= 1f - fill.value
                    drawCircle(
                        if (lit) colors.primary else colors.onSurfaceVariant,
                        (0.8f + 1.8f * depth).dp.toPx(),
                        center + Offset(cos(a) * ring, -y) * (r * swell),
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
