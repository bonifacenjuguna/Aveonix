package com.aveonix.app.ui

import android.content.Context
import android.webkit.WebView
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.delay

private class ScrollingWebView(context: Context) : WebView(context) {
    var moved: () -> Unit = {}
    fun range() = computeVerticalScrollRange()
    fun seen() = computeVerticalScrollExtent()

    override fun onScrollChanged(l: Int, t: Int, oldl: Int, oldt: Int) {
        super.onScrollChanged(l, t, oldl, oldt)
        moved()
    }
}

/** A web view with the drag handle on its right edge and a tap for full screen. */
@Composable
internal fun WebPage(onTap: () -> Unit, setUp: WebView.() -> Unit, update: (WebView) -> Unit) {
    val tap by rememberUpdatedState(onTap)
    var page by remember { mutableStateOf<ScrollingWebView?>(null) }
    var scrolls by remember { mutableIntStateOf(0) }
    var moving by remember { mutableStateOf(false) }
    LaunchedEffect(scrolls) {
        if (scrolls > 0) {
            moving = true
            delay(150)
            moving = false
        }
    }
    Box(
        Modifier.fillMaxSize().pixelScroll(
            key = Unit,
            moving = { moving },
            // Reading the count redraws the handle as the page moves.
            range = { scrolls; page?.range() ?: 0 },
            seen = { page?.seen() ?: 0 },
            at = { page?.scrollY ?: 0 },
            jump = { y -> page?.let { it.scrollTo(it.scrollX, y) } },
        ),
    ) {
        AndroidView(
            { context ->
                ScrollingWebView(context).apply {
                    setUp()
                    onStillTap { tap() }
                    moved = { scrolls++ }
                    page = this
                }
            },
            Modifier.fillMaxSize(),
            update = { update(it) },
        )
    }
}
