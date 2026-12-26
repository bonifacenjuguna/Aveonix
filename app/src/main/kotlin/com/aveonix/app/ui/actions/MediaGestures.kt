package com.aveonix.app.ui.actions

import androidx.compose.material3.Text
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.graphics.Shadow
import kotlin.math.roundToInt
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlin.math.abs

/*
 * Shared by the audio player, and meant for the video player too.
 * Video: left half of onVertical = brightness (yellow LevelBar on the left),
 * right half = volume (blue LevelBar on the right). Double tap = 10 seconds.
 */
fun Modifier.mediaGestures(
    onSide: (next: Boolean) -> Unit,
    onVertical: (change: Float, leftHalf: Boolean) -> Unit,
    onDoubleTap: (forward: Boolean) -> Unit,
) = pointerInput(Unit) {
    var last = 0L
    var side = false
    detectTapGestures(onTap = {
        val now = android.os.SystemClock.uptimeMillis()
        val forward = it.x > size.width / 2
        if (now - last < 600 && forward == side) onDoubleTap(forward)
        last = now
        side = forward
    })
}.pointerInput(Unit) {
    var x = 0f
    var y = 0f
    var left = false
    var side = false
    detectDragGestures(
        onDragStart = { x = 0f; y = 0f; left = it.x < size.width / 2; side = it.x < size.width * 0.4f || it.x > size.width * 0.6f },
        onDragEnd = { if (abs(x) > abs(y) && abs(x) > size.width / 5) onSide(x < 0) },
    ) { change, drag ->
        change.consume()
        x += drag.x
        y += drag.y
        if (side && abs(y) > 16.dp.toPx() && abs(y) > abs(x) * 1.3f) onVertical(-drag.y / size.height * 0.8f, left)
    }
}

val VolumeBlue = Color(0xFF0A6CFF)
val BrightnessYellow = Color(0xFFFFC629)
private val BoostGreen = Color(0xFF22C55E)

/** The tall level pill that shows while swiping, with the percentage above it. */
@Composable
fun LevelBar(level: Float, color: Color, icon: ImageVector, modifier: Modifier, percent: Int = (level * 100).roundToInt()) {
    // A fixed width, so the pill stays put while the reading grows from 9% to 200%.
    Column(modifier.width(88.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            "$percent%", color = Color.White, maxLines = 1, softWrap = false,
            style = MaterialTheme.typography.titleLarge.copy(
                fontWeight = FontWeight.Black, fontStyle = FontStyle.Italic, fontFeatureSettings = "tnum",
                shadow = Shadow(if (percent > 100) BoostGreen else Color.Black, blurRadius = 16f),
            ),
        )
        Box(Modifier.size(46.dp, 170.dp).clip(RoundedCornerShape(23.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh), Alignment.BottomCenter) {
            Box(Modifier.fillMaxWidth().fillMaxHeight(level.coerceIn(0f, 1f)).background(if (percent > 100) BoostGreen else color))
            Icon(icon, null, Modifier.padding(bottom = 14.dp).size(24.dp), tint = if (level > 0.2f) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface)
        }
    }
}
