package com.aveonix.app.ui.lock

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.aveonix.app.AveonixViewModel
import com.aveonix.app.R
import com.aveonix.app.ui.icons.Glyphs

/** Sits last in the app, so its window covers the screen and any open dialog. */
@Composable
fun LockGate(model: AveonixViewModel) {
    val lock = model.lock
    val activity = LocalActivity.current
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { if (activity?.isChangingConfigurations != true && !com.aveonix.app.PlayerActivity.showing && !com.aveonix.app.PlayerActivity.pip) lock.leave() }
    LifecycleEventEffect(Lifecycle.Event.ON_START) { lock.comeBack() }
    if (!lock.locked) return

    val context = LocalContext.current
    var asking by remember { mutableStateOf(false) }
    var asked by remember { mutableStateOf(false) }
    val unlock = rememberPhoneUnlock { passed ->
        asking = false
        if (passed) lock.open()
    }
    fun ask() {
        if (asking) return
        asking = true
        unlock()
    }
    // Ask once per visit; the button asks again. Some phones stop the app while their unlock screen is up.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { if (!asking) asked = false }
    LifecycleResumeEffect(Unit) {
        // With the phone's own lock removed there is nothing left to ask for.
        if (!phoneIsSecured(context)) lock.choose(false)
        else if (!asked) {
            asked = true
            ask()
        }
        onPauseOrDispose { }
    }

    Dialog(
        onDismissRequest = { activity?.moveTaskToBack(true) },
        properties = DialogProperties(dismissOnClickOutside = false, usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        val colors = MaterialTheme.colorScheme
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.safeDrawingPadding().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(Modifier.weight(1f))
                Box(Modifier.size(120.dp).clip(CircleShape).background(colors.primaryContainer), Alignment.Center) {
                    Icon(Glyphs.Lock, null, Modifier.size(52.dp), tint = colors.onPrimaryContainer)
                }
                Text(stringResource(R.string.lock_title), Modifier.padding(top = 24.dp), style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.weight(1f))
                // Music keeps playing behind the lock, so it can be paused from here.
                if (model.player.current != null) Row(
                    Modifier.fillMaxWidth().padding(bottom = 12.dp).clip(RoundedCornerShape(24.dp))
                        .background(colors.surfaceContainerHigh).padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilledTonalIconButton({ model.player.toggle() }, Modifier.size(36.dp)) {
                        Icon(
                            if (model.player.playing) Glyphs.Pause else Glyphs.Play,
                            stringResource(if (model.player.playing) R.string.pause else R.string.play),
                        )
                    }
                    Text(model.player.title, Modifier.padding(start = 12.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Button(::ask, Modifier.fillMaxWidth().height(60.dp)) {
                    Icon(Glyphs.Fingerprint, null)
                    Text(stringResource(R.string.lock_unlock), Modifier.padding(start = 12.dp), style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}
