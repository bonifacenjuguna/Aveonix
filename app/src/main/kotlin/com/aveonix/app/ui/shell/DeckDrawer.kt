package com.aveonix.app.ui.shell

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.width
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** A standard side drawer that slides over the screen. */
@Composable
fun DeckDrawer(
    open: Boolean,
    onClose: () -> Unit,
    drawer: @Composable (progress: () -> Float) -> Unit,
    content: @Composable () -> Unit,
) {
    val state = rememberDrawerState(if (open) DrawerValue.Open else DrawerValue.Closed)
    LaunchedEffect(open) { if (open) state.open() else state.close() }
    // Keep the caller in step when a swipe or scrim tap closes the drawer.
    LaunchedEffect(state) {
        var was = state.currentValue
        snapshotFlow { state.currentValue }.collect {
            if (was == DrawerValue.Open && it == DrawerValue.Closed) onClose()
            was = it
        }
    }
    ModalNavigationDrawer(
        drawerState = state,
        gesturesEnabled = open,
        drawerContent = { ModalDrawerSheet(Modifier.width(236.dp)) { drawer { 1f } } },
        content = content,
    )
    BackHandler(enabled = open, onBack = onClose)
}
