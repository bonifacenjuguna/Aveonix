package com.aveonix.app.ui.actions

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aveonix.app.Player
import com.aveonix.app.R
import com.aveonix.app.ui.theme.LocalReducedMotion
import com.aveonix.app.ui.theme.Motion
import kotlin.math.*
import kotlinx.coroutines.delay

/** A small bar that grows into the full player. */
@Composable
fun PlayerDock(player: Player, modifier: Modifier) {
    val song = player.current ?: return
    var full by remember { mutableStateOf(false) }
    var at by remember { mutableIntStateOf(0) }
    LaunchedEffect(song.path, player.playing) {
        do {
            at = player.position
            delay(500)
        } while (player.playing)
    }
    BackHandler(enabled = full) { full = false }
    Surface(
        modifier
            .navigationBarsPadding()
            .padding(start = 12.dp, end = 12.dp, bottom = if (full) 12.dp else 96.dp)
            .animateContentSize(Motion.smooth())
            .fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shadowElevation = 16.dp,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (full) {
                TextButton({ full = false }) { Text(stringResource(R.string.minimize)) }
                Morph(player.playing)
            }
            Row(
                Modifier.fillMaxWidth().clickable { full = !full }.padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(song.name, Modifier.weight(1f), maxLines = if (full) 3 else 1, overflow = TextOverflow.Ellipsis)
                if (!full) {
                    TextButton(player::toggle) { Text(stringResource(if (player.playing) R.string.pause else R.string.play)) }
                    TextButton(player::stop) { Text(stringResource(R.string.close)) }
                }
            }
            if (full) {
                val length = player.duration.coerceAtLeast(1)
                Slider(
                    at.toFloat().coerceIn(0f, length.toFloat()),
                    { at = it.toInt(); player.seek(at) },
                    Modifier.padding(horizontal = 20.dp),
                    valueRange = 0f..length.toFloat(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TextButton({ player.skip(-1) }) { Text(stringResource(R.string.previous)) }
                    Button(player::toggle) { Text(stringResource(if (player.playing) R.string.pause else R.string.play)) }
                    TextButton({ player.skip(1) }) { Text(stringResource(R.string.next)) }
                }
                TextButton(player::nextSpeed, Modifier.padding(bottom = 8.dp)) { Text("${player.speed}x") }
            }
        }
    }
}

/** A living shape: a calm circle when paused, rippling into new forms while playing. */
@Composable
private fun Morph(playing: Boolean) {
    val colors = MaterialTheme.colorScheme
    val energy by animateFloatAsState(if (playing) 1f else 0f, Motion.smooth(), label = "energy")
    val time = if (LocalReducedMotion.current) null else rememberInfiniteTransition(label = "morph").animateFloat(
        0f, 6.2831855f, infiniteRepeatable(tween(9000, easing = LinearEasing)), label = "time",
    )
    Canvas(Modifier.size(220.dp)) {
        val t = time?.value ?: 0f
        for (layer in 0..2) {
            val path = Path()
            for (i in 0..120) {
                val a = i * 6.2831855f / 120
                val wave = sin(a * (3 + layer) + t * (layer + 1)) + 0.6f * sin(a * 5 - t * 2)
                val r = size.minDimension * (0.36f - layer * 0.05f) * (1f + 0.14f * wave * energy)
                val x = center.x + cos(a) * r
                val y = center.y + sin(a) * r
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
            drawPath(path, Brush.linearGradient(listOf(colors.primary, colors.tertiary)), alpha = 0.35f + layer * 0.25f)
        }
    }
}
