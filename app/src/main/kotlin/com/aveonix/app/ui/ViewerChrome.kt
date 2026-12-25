package com.aveonix.app.ui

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

/** A small icon button for the slim top bar. */
@Composable
internal fun BarIcon(icon: ImageVector, label: String, tint: Color = Color.Unspecified, click: () -> Unit) {
    IconButton(click, Modifier.size(44.dp)) {
        if (tint == Color.Unspecified) Icon(icon, label, Modifier.size(22.dp)) else Icon(icon, label, Modifier.size(22.dp), tint = tint)
    }
}

@Composable
internal fun MenuRow(label: String, icon: ImageVector, act: () -> Unit) =
    DropdownMenuItem({ Text(label) }, act, leadingIcon = { Icon(icon, null) })
