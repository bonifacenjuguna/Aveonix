package com.aveonix.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.sp
import com.aveonix.app.ui.icons.Glyphs
import android.view.GestureDetector
import android.view.MotionEvent
import android.webkit.WebView
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.size

/** Hides the phone's own bars while a file view is full screen. Call from inside the dialog. */
@Composable
internal fun Immersive(full: Boolean) {
    val view = LocalView.current
    val window = (view.parent as? DialogWindowProvider)?.window ?: return
    DisposableEffect(full) {
        val bars = WindowInsetsControllerCompat(window, view)
        bars.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (full) bars.hide(WindowInsetsCompat.Type.systemBars()) else bars.show(WindowInsetsCompat.Type.systemBars())
        onDispose { bars.show(WindowInsetsCompat.Type.systemBars()) }
    }
}

/** A still tap, leaving drags to whatever scrolls underneath. */
internal fun Modifier.onStillTap(action: () -> Unit): Modifier =
    pointerInput(action) { detectTapGestures(onTap = { action() }) }

/** The same for a web view. Taps on links are left alone. */
@android.annotation.SuppressLint("ClickableViewAccessibility")
internal fun WebView.onStillTap(action: () -> Unit) {
    val taps = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
        override fun onDown(e: MotionEvent) = true
        override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
            val type = hitTestResult.type
            val link = type == WebView.HitTestResult.SRC_ANCHOR_TYPE || type == WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE ||
                type == WebView.HitTestResult.EMAIL_TYPE || type == WebView.HitTestResult.PHONE_TYPE
            if (!link) action()
            return false
        }
    })
    setOnTouchListener { _, event ->
        taps.onTouchEvent(event)
        false // The page still scrolls and zooms itself.
    }
}

/** Signs everyone knows stay bare, as does every top bar ([words] false); other icons carry a short word. */
@Composable
internal fun WordButton(
    click: () -> Unit, icon: ImageVector, label: String, modifier: Modifier = Modifier,
    enabled: Boolean = true, tint: Color = Color.Unspecified, on: Boolean = false, words: Boolean = true,
) {
    val colour = (if (tint == Color.Unspecified) androidx.compose.material3.LocalContentColor.current else tint)
        .let { if (enabled) it else it.copy(alpha = 0.38f) }
    val bare = !words || icon in listOf(Glyphs.Back, Glyphs.Close, Glyphs.Menu, Glyphs.More, Glyphs.Search, Glyphs.Undo, Glyphs.Redo,
        Glyphs.Play, Glyphs.Pause, Glyphs.Next, Glyphs.Previous)
    val word = when {
        label.startsWith("Page colour") -> "Colour"
        label.startsWith("Go to the ") -> label.removePrefix("Go to the ").replaceFirstChar { it.uppercase() }
        label == "Find and replace" -> "Find"
        label == "Replace this match" -> "Replace"
        label == "Bigger preview" -> "Bigger"
        label == "Show the tools" -> "Tools"
        label == "Remove from history" -> "Remove"
        else -> label
    }
    androidx.compose.foundation.layout.Column(
        modifier.then(Modifier.defaultMinSize(44.dp, 44.dp))
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
            .background(if (on) Color.White.copy(alpha = 0.3f) else Color.Transparent)
            .clickable(enabled = enabled, onClick = click).padding(horizontal = 3.dp),
        androidx.compose.foundation.layout.Arrangement.Center, androidx.compose.ui.Alignment.CenterHorizontally,
    ) {
        Icon(icon, if (bare) label else null, Modifier.size(22.dp), tint = colour)
        if (!bare) Text(word, color = colour, maxLines = 1, fontSize = 10.sp, lineHeight = 12.sp)
    }
}

/** A button for the slim top bar. */
@Composable
internal fun BarIcon(icon: ImageVector, label: String, tint: Color = Color.Unspecified, words: Boolean = false, click: () -> Unit) =
    WordButton(click, icon, label, tint = tint, words = words)

@Composable
internal fun MenuRow(label: String, icon: ImageVector, act: () -> Unit) =
    DropdownMenuItem({ Text(label) }, act, leadingIcon = { Icon(icon, null) })
