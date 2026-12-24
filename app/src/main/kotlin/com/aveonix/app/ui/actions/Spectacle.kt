package com.aveonix.app.ui.actions

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.aveonix.app.AveonixViewModel
import com.aveonix.app.R
import com.aveonix.app.ui.theme.LocalReducedMotion
import kotlin.math.*
import kotlin.random.Random

/** Progress as liquid filling an orb. It goes still when paused or motion is reduced. */
@Composable
fun LiquidOrb(fraction: Float, paused: Boolean) {
    val color = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.surfaceContainerLowest
    val still = LocalReducedMotion.current || paused
    val phase = if (still) 0f else rememberInfiniteTransition(label = "wave").animateFloat(
        0f, 2 * PI.toFloat(), infiniteRepeatable(tween(1100, easing = LinearEasing)), label = "phase",
    ).value
    Canvas(Modifier.size(44.dp).clip(CircleShape)) {
        drawCircle(track)
        for ((shift, alpha) in listOf(2.2f to 0.45f, 0f to 1f)) {
            val level = size.height * (1f - fraction.coerceIn(0.05f, 1f))
            val path = Path().apply {
                moveTo(0f, size.height)
                for (i in 0..24) {
                    val x = size.width * i / 24
                    lineTo(x, level + sin(phase + shift + i / 24f * 2 * PI.toFloat()) * 3.dp.toPx())
                }
                lineTo(size.width, size.height)
                close()
            }
            drawPath(path, color, alpha)
        }
    }
}

/** Embers and a shockwave when items go to the trash. */
@Composable
fun EmberBurst(trigger: Int) {
    if (LocalReducedMotion.current) return
    val time = remember { Animatable(1f) }
    var seen by remember { mutableIntStateOf(trigger) }
    LaunchedEffect(trigger) {
        if (trigger != seen) {
            seen = trigger
            time.snapTo(0f)
            time.animateTo(1f, tween(1100, easing = LinearEasing))
        }
    }
    val colors = listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.tertiary, MaterialTheme.colorScheme.onSurface)
    val embers = remember(trigger) {
        List(140) { Triple(Random.nextFloat() * 2 * PI.toFloat(), 0.2f + Random.nextFloat(), Random.nextInt(3)) }
    }
    Canvas(Modifier.fillMaxSize()) {
        val t = time.value
        if (t >= 1f) return@Canvas
        val origin = Offset(size.width / 2, size.height * 0.75f)
        val out = 1f - (1f - t).pow(3)
        drawCircle(colors[0], size.width * out, origin, (1f - t) * 0.5f,
            androidx.compose.ui.graphics.drawscope.Stroke(10.dp.toPx() * (1f - t)))
        for ((angle, speed, c) in embers) {
            val d = out * speed * size.width * 0.7f
            val p = origin + Offset(cos(angle) * d, sin(angle) * d + t * t * size.height * 0.3f)
            val tail = Offset(cos(angle), sin(angle)) * (24.dp.toPx() * (1f - t) * speed)
            drawLine(colors[c], p - tail, p, 3.dp.toPx() * (1f - t), alpha = 1f - t)
        }
    }
}

@Composable
fun ClashDialog(model: AveonixViewModel) {
    val where = model.clash ?: return
    AlertDialog(
        onDismissRequest = model::dismissClash,
        title = { Text(stringResource(R.string.clash_title)) },
        text = { Text(stringResource(R.string.clash_body)) },
        confirmButton = { TextButton({ model.drop(where, false) }) { Text(stringResource(R.string.keep_both)) } },
        dismissButton = { TextButton({ model.drop(where, true) }) { Text(stringResource(R.string.skip)) } },
    )
}

@Composable
fun TrashScreen(model: AveonixViewModel) {
    val entries = model.trash ?: return
    var sure by remember { mutableStateOf(false) }
    Dialog(model::closeTrash, DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.safeDrawingPadding().padding(16.dp)) {
                Text(stringResource(R.string.drawer_trash), style = MaterialTheme.typography.headlineMedium)
                if (entries.isEmpty()) Text(stringResource(R.string.trash_empty))
                LazyColumn(Modifier.weight(1f)) {
                    items(entries, key = { it.box.path }) { entry ->
                        ListItem(
                            modifier = Modifier.animateItem(),
                            headlineContent = { Text(entry.item.name) },
                            supportingContent = { Text(entry.from.parent.orEmpty()) },
                            trailingContent = { TextButton({ model.restore(listOf(entry)) }) { Text(stringResource(R.string.restore)) } },
                        )
                    }
                }
                Row {
                    TextButton(model::closeTrash) { Text(stringResource(R.string.close)) }
                    Spacer(Modifier.weight(1f))
                    if (entries.isNotEmpty()) TextButton({
                        if (sure) model.purge(entries)
                        sure = !sure
                    }) { Text(stringResource(if (sure) R.string.empty_confirm else R.string.empty_trash)) }
                }
            }
        }
    }
}
