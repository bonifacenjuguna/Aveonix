package com.aveonix.app.ui

import android.Manifest
import android.graphics.Color as AndroidColor
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import com.aveonix.app.AveonixViewModel
import com.aveonix.app.Tab
import com.aveonix.app.data.StorageAccess
import com.aveonix.app.ui.actions.OperationOverlay
import com.aveonix.app.ui.screens.AccessScreen
import com.aveonix.app.ui.screens.BrowseScreen
import com.aveonix.app.ui.screens.HomeScreen
import com.aveonix.app.ui.screens.ToolsScreen
import com.aveonix.app.ui.shell.DeckDrawer
import com.aveonix.app.ui.shell.DeckIntro
import com.aveonix.app.ui.shell.DrawerContent
import com.aveonix.app.ui.shell.FloatingBar
import com.aveonix.app.ui.shell.rememberBarScrollState
import com.aveonix.app.ui.theme.AveonixTheme
import com.aveonix.app.ui.theme.LocalReducedMotion
import com.aveonix.app.ui.theme.Motion
import com.aveonix.app.ui.theme.isDark

@Composable
fun AveonixApp(playIntro: Boolean, model: AveonixViewModel = viewModel()) {
    val context = LocalContext.current
    val dark = isDark(model.themeMode)
    val systemAnimationsOff = remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }

    val activity = LocalActivity.current as? ComponentActivity
    SideEffect {
        val bars = if (dark) {
            SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        } else {
            SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
        }
        activity?.enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
    }

    LifecycleResumeEffect(Unit) {
        model.refresh()
        onPauseOrDispose { }
    }

    CompositionLocalProvider(LocalReducedMotion provides (model.reduceMotion || systemAnimationsOff)) {
        AveonixTheme(dark, model.accent) {
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                var intro by rememberSaveable { mutableStateOf(playIntro) }
                var wasDenied by rememberSaveable { mutableStateOf(false) }
                LaunchedEffect(model.hasAccess) {
                    when (model.hasAccess) {
                        false -> wasDenied = true
                        // Access was just granted: the Deck assembles itself.
                        true -> if (wasDenied) {
                            wasDenied = false
                            intro = true
                        }
                        null -> Unit
                    }
                }

                when (model.hasAccess) {
                    true -> Shell(model)
                    false -> AccessRequest(model)
                    null -> Unit
                }

                if (intro && !LocalReducedMotion.current) DeckIntro(onDone = { intro = false })
            }
        }
    }
}

@Composable
private fun AccessRequest(model: AveonixViewModel) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val legacyRequest = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        model.refresh()
    }
    AccessScreen(
        denied = model.askedForAccess,
        onGrant = {
            val blocked = model.askedForAccess &&
                activity?.shouldShowRequestPermissionRationale(Manifest.permission.WRITE_EXTERNAL_STORAGE) == false
            model.onAccessRequested()
            if (StorageAccess.usesSettingsScreen) {
                StorageAccess.openAllFilesSettings(context)
            } else if (blocked) {
                StorageAccess.openAppDetails(context)
            } else {
                legacyRequest.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            }
        },
    )
}

@Composable
private fun Shell(model: AveonixViewModel) {
    var drawerOpen by rememberSaveable { mutableStateOf(false) }
    val barState = rememberBarScrollState()
    val reduced = LocalReducedMotion.current

    // Registered in order of priority: the last enabled handler wins.
    BackHandler(enabled = model.tab != Tab.HOME) { model.select(Tab.HOME) }

    DeckDrawer(
        open = drawerOpen,
        onClose = { drawerOpen = false },
        drawer = { progress ->
            DrawerContent(
                model = model,
                progress = progress,
                onOpenVolume = { path ->
                    model.browse(path)
                    drawerOpen = false
                },
            )
        },
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .nestedScroll(barState.connection),
        ) {
            AnimatedContent(
                targetState = model.tab,
                transitionSpec = {
                    if (reduced) {
                        fadeIn(Motion.fade()) togetherWith fadeOut(Motion.fade())
                    } else {
                        val direction = if (targetState.ordinal > initialState.ordinal) 1 else -1
                        (slideInHorizontally(Motion.smooth()) { it / 4 * direction } + fadeIn(Motion.smooth())) togetherWith
                            (slideOutHorizontally(Motion.smooth()) { -it / 4 * direction } + fadeOut(Motion.quick()))
                    }
                },
                label = "tabs",
            ) { tab ->
                when (tab) {
                    Tab.HOME -> HomeScreen(model, onMenu = { drawerOpen = true })
                    Tab.BROWSE -> BrowseScreen(model, backEnabled = !drawerOpen, onMenu = { drawerOpen = true })
                    Tab.TOOLS -> ToolsScreen(onMenu = { drawerOpen = true })
                }
            }

            // Selection and carry bring their own controls, so the tabs step aside.
            val inTask = model.tab == Tab.BROWSE &&
                (model.selection.isNotEmpty() || model.carry != null || model.editing != null)
            AnimatedVisibility(
                visible = !inTask,
                enter = slideInVertically(Motion.smooth()) { it } + fadeIn(Motion.smooth()),
                exit = slideOutVertically(Motion.quick()) { it } + fadeOut(Motion.quick()),
                modifier = Modifier.align(Alignment.BottomCenter),
            ) {
                FloatingBar(
                    selected = model.tab,
                    compact = barState.compact,
                    onSelect = {
                        barState.expand()
                        model.select(it)
                    },
                )
            }

            OperationOverlay(model, raised = inTask)
        }
    }
}
