package com.aveonix.app.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.aveonix.app.R
import com.aveonix.app.ui.icons.Glyphs
import com.aveonix.app.ui.theme.LocalReducedMotion

/** A lock that floats, with rings spreading from it. Still when motion is reduced. */
@Composable
private fun Beacon(size: Int) {
    val still = LocalReducedMotion.current
    val loop = rememberInfiniteTransition(label = "beacon")
    val wave by loop.animateFloat(0f, 1f, infiniteRepeatable(tween(2600, easing = LinearEasing)), label = "wave")
    val bob by loop.animateFloat(-1f, 1f, infiniteRepeatable(tween(1800), RepeatMode.Reverse), label = "bob")
    val ink = MaterialTheme.colorScheme.primary
    Box(Modifier.size(size.dp), Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val most = this.size.minDimension / 2
            repeat(3) {
                val at = if (still) (it + 1) / 4f else (wave + it / 3f) % 1f
                drawCircle(ink.copy(alpha = 0.45f * (1f - at)), most * (0.45f + 0.55f * at), style = Stroke(1.5.dp.toPx()))
            }
        }
        Box(
            Modifier.size((size * 0.46f).dp).graphicsLayer { translationY = if (still) 0f else bob * 4.dp.toPx() }
                .clip(CircleShape).background(Glow),
            Alignment.Center,
        ) { Icon(Glyphs.Lock, null, Modifier.size((size * 0.2f).dp), tint = Color.White) }
    }
}

@Composable
private fun Allow(label: String, tap: () -> Unit) {
    Text(
        label, Modifier.clip(CircleShape).background(Glow).clickable(onClick = tap).padding(horizontal = 26.dp, vertical = 11.dp),
        color = Color.White, fontWeight = FontWeight.Bold,
    )
}

/** Floats at the top of Home until access is given. */
@Composable
internal fun AccessBeacon(onGrant: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), Arrangement.Center, Alignment.CenterHorizontally) {
        Beacon(118)
        Text("Your files are waiting", Modifier.padding(bottom = 10.dp), style = MaterialTheme.typography.titleMedium)
        Allow(stringResource(R.string.access_grant), onGrant)
    }
}

/** First launch, and again when something that needs files is tapped. */
@Composable
fun AccessScreen(denied: Boolean, onGrant: () -> Unit, onLater: () -> Unit) {
    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            .pointerInput(Unit) { detectTapGestures { } }.safeDrawingPadding().padding(32.dp),
        Arrangement.Center, Alignment.CenterHorizontally,
    ) {
        Beacon(190)
        Text(
            stringResource(if (denied) R.string.access_denied_title else R.string.access_title),
            Modifier.padding(top = 16.dp), style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center,
        )
        Text(
            stringResource(if (denied) R.string.access_denied_body else R.string.access_body),
            Modifier.padding(top = 10.dp, bottom = 24.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
        )
        Allow(stringResource(if (denied) R.string.access_retry else R.string.access_grant), onGrant)
        TextButton(onLater, Modifier.padding(top = 6.dp)) { Text("Not now") }
    }
}
