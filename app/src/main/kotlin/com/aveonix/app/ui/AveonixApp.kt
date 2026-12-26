package com.aveonix.app.ui

import com.aveonix.app.ui.lock.LockGate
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
import androidx.compose.ui.Modifier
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
import com.aveonix.app.ui.screens.AudioEditorWindow
import com.aveonix.app.ui.shell.DeckDrawer
import com.aveonix.app.ui.shell.DrawerContent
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
        AveonixTheme(dark, model.themeMode == com.aveonix.app.data.ThemeMode.BLACK) {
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

                val granted = model.hasAccess
                if (granted == true || (granted == false && model.skippedAccess)) Shell(model)
                if (granted == true) {
                    LaunchedEffect(model.shortcut, model.volumes) { model.runShortcut() }
                    Incoming(model)
                    if (!model.lock.locked) ShareIn(model)
                }
                if (granted == false && (!model.skippedAccess || model.askingAccess)) {
                    BackHandler(enabled = model.askingAccess) { model.askingAccess = false }
                    AccessScreen(model.askedForAccess, rememberAccessRequest(model)) { model.accessLater() }
                }

                com.aveonix.app.ui.screens.WatchStorage(model)
                if (!model.lock.locked) model.audioEdit?.let { AudioEditorWindow(model, it) }
                if (!model.lock.locked) model.videoEdit?.let { com.aveonix.app.ui.screens.VideoEditorWindow(model, it) { model.videoEdit = null } }

                LockGate(model)
            }
        }
    }
}

/** Opens whichever system page or dialog grants file access on this Android version. */
@Composable
internal fun rememberAccessRequest(model: AveonixViewModel): () -> Unit {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val legacyRequest = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        model.refresh()
    }
    return {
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
    }
}

@Composable
private fun Shell(model: AveonixViewModel) {
    var drawerOpen by rememberSaveable { mutableStateOf(false) }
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
                onClose = { drawerOpen = false },
            )
        },
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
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
                    Tab.BROWSE -> BrowseScreen(model, backEnabled = !drawerOpen)
                    Tab.STORAGE -> com.aveonix.app.ui.screens.StorageScreen(model)
                    Tab.TOOLS -> ToolsScreen(model, onMenu = { drawerOpen = true })
                }
            }

            val inTask = model.tab == Tab.BROWSE &&
                (model.selection.isNotEmpty() || model.carry != null || model.editing != null)

            OperationOverlay(model, raised = inTask)
        }
    }
}
