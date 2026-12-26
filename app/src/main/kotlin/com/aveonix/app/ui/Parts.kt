package com.aveonix.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import com.aveonix.app.ui.theme.Motion
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aveonix.app.ui.icons.Glyphs
import com.aveonix.app.ui.theme.LocalReducedMotion
import com.aveonix.core.SortOrder
import kotlinx.coroutines.delay

/** The one accent: what is playing, what is chosen. */
@Composable
fun accentBlue(): Color =
    if (MaterialTheme.colorScheme.background.luminance() < 0.5f) Color(0xFF6EA8FF) else Color(0xFF1667D9)

/** Blue-grey laid behind or over anything that is selected. */
val SelectionWash = Color(0xFF7D97C2).copy(alpha = 0.26f)

/** Sits at the far end of a row, never on the logo. */
@Composable
fun SelectMark(on: Boolean, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(8.dp)
    val pop by animateFloatAsState(if (on) 1f else 0.9f, Motion.playful(), label = "tick")
    Box(
        modifier.padding(12.dp).size(24.dp)
            .graphicsLayer { scaleX = pop; scaleY = pop }
            .background(if (on) colors.primary else colors.surfaceContainerHigh.copy(alpha = 0.7f), shape)
            .border(1.5.dp, if (on) colors.primary else colors.onSurfaceVariant, shape),
        Alignment.Center,
    ) {
        if (on) Icon(Glyphs.Check, null, Modifier.size(16.dp), tint = colors.onPrimary)
    }
}

/** The name of the song that is playing: blue, gliding slowly from left to right. */
@Composable
fun NowPlayingName(text: String, modifier: Modifier = Modifier) {
    val still = LocalReducedMotion.current
    val blue = accentBlue()
    val style = LocalTextStyle.current.copy(fontWeight = FontWeight.SemiBold)
    if (still) {
        Text(text, modifier, color = blue, style = style, maxLines = 1, overflow = TextOverflow.Ellipsis)
        return
    }
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    BoxWithConstraints(modifier.clipToBounds()) {
        val width = remember(text, style) { measurer.measure(text, style, softWrap = false, maxLines = 1).size.width }
        val gap = with(density) { 56.dp.roundToPx() }
        val period = maxOf(constraints.maxWidth, width + gap)
        val millis = (period / with(density) { 28.dp.toPx() } * 1000).toInt()
        val shift = remember(text, period) { Animatable(0f) }
        LaunchedEffect(shift) {
            delay(1200)
            shift.animateTo(period.toFloat(), infiniteRepeatable(tween(millis, easing = LinearEasing)))
        }
        // Two copies one period apart, so the name re-enters as it leaves.
        listOf(0, -period).forEach { start ->
            Text(
                text,
                Modifier.wrapContentWidth(Alignment.Start, unbounded = true)
                    .graphicsLayer { translationX = start + shift.value }
                    .then(if (start == 0) Modifier else Modifier.clearAndSetSemantics { }),
                color = blue, style = style, maxLines = 1, softWrap = false,
            )
        }
    }
}

fun sortLabel(order: SortOrder) = when (order) {
    SortOrder.NAME_AZ -> "File name (A to Z)"
    SortOrder.NAME_ZA -> "File name (Z to A)"
    SortOrder.NEWEST -> "Modified (newest first)"
    SortOrder.OLDEST -> "Modified (oldest first)"
    SortOrder.TYPE_AZ -> "Type (A to Z)"
    SortOrder.TYPE_ZA -> "Type (Z to A)"
    SortOrder.LARGEST -> "Size (largest first)"
    SortOrder.SMALLEST -> "Size (smallest first)"
}

/** The arrows button and its "Sort by" list; the one in use is blue. */
@Composable
fun SortButton(labels: List<String>, chosen: Int, pick: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        com.aveonix.app.ui.WordButton({ open = true }, Glyphs.Sort, "Sort by", words = false)
        DropdownMenu(open, { open = false }) {
            Text(
                "SORT BY", Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            labels.forEachIndexed { i, label ->
                DropdownMenuItem(
                    { Text(label, color = if (i == chosen) accentBlue() else MaterialTheme.colorScheme.onSurface) },
                    { open = false; pick(i) },
                )
            }
        }
    }
}

/** The icon that stands for a command; its words are still read out by screen readers. */
fun iconFor(label: String): ImageVector? {
    val l = label.lowercase()
    fun has(vararg words: String) = words.any { it in l }
    return when {
        has("select all") -> Glyphs.SelectAll
        has("cancel", "close", "not now", "stop") -> Glyphs.Close
        has("done", "select") -> Glyphs.Check
        has("undo", "reset", "start over") -> Glyphs.Undo
        has("clear", "delete", "remove") -> Glyphs.Trash
        has("save") -> Glyphs.Save
        has("share") -> Glyphs.Share
        has("open folder", "show in") || l == "show" -> Glyphs.Browse
        has("pause") -> Glyphs.Pause
        has("continue", "keep going", "keep editing", "resume") -> Glyphs.Play
        has("keep both", "compare") -> Glyphs.Copy
        has("skip") -> Glyphs.Next
        has("rename") -> Glyphs.Rename
        has("rotate", "refresh") -> Glyphs.Rotate
        has("turn on", "settings") -> Glyphs.Gear
        has("cover", "resize") -> if (has("resize")) Glyphs.Resize else Glyphs.Image
        has("create", "new") -> Glyphs.Plus
        has("up") && l.length == 2 -> Glyphs.Back
        has("pdf") -> Glyphs.Document
        has("details", "info") -> Glyphs.Info
        has("vault") -> Glyphs.Lock
        has("hide", "hidden") -> Glyphs.EyeOff
        has("list") -> Glyphs.Rows
        has("grid") -> Glyphs.Grid
        has("audio") -> Glyphs.Audio
        has("editor") -> Glyphs.Edit
        else -> null
    }
}

/** A command as its icon with its word underneath; anything without a fitting icon is words only. */
@Composable
fun IconAct(
    onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = iconFor(label),
) {
    TextButton(onClick, modifier, enabled, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 6.dp)) {
        androidx.compose.foundation.layout.Column(horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
            if (icon != null) Icon(icon, null)
            Text(label, style = MaterialTheme.typography.labelMedium, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
    }
}
