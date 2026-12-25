package com.aveonix.app.ui.lock

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.aveonix.app.AveonixViewModel
import com.aveonix.app.R
import com.aveonix.app.ui.icons.Glyphs

@Composable
fun AppLockScreen(model: AveonixViewModel, onClose: () -> Unit) {
    val lock = model.lock
    val context = LocalContext.current
    val activity = LocalActivity.current
    var secured by remember { mutableStateOf(phoneIsSecured(context)) }
    LifecycleResumeEffect(Unit) {
        secured = phoneIsSecured(context)
        onPauseOrDispose { }
    }
    var turningOn by remember { mutableStateOf(true) }
    // Both turning it on and off are proved with the phone's unlock.
    val unlock = rememberPhoneUnlock { passed ->
        lock.confirming = false
        if (passed) lock.choose(turningOn)
        // Left the app instead of answering: lock it, as leaving normally would.
        else if ((activity as? LifecycleOwner)?.lifecycle?.currentState?.isAtLeast(Lifecycle.State.STARTED) == false) lock.lockNow()
    }
    fun change(on: Boolean) {
        turningOn = on
        lock.confirming = true
        unlock()
    }

    Dialog(onClose, DialogProperties(usePlatformDefaultWidth = false)) {
        val colors = MaterialTheme.colorScheme
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.safeDrawingPadding()) {
                Row(Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClose) { Icon(Glyphs.Back, stringResource(R.string.back_label)) }
                    Text(stringResource(R.string.lock_app), style = MaterialTheme.typography.headlineSmall)
                }
                Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp)) {
                    Row(
                        Modifier.fillMaxWidth()
                            .toggleable(lock.enabled, enabled = secured, role = Role.Switch, onValueChange = ::change)
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // The only ornament: the lock closes and fills as it is switched on.
                        val disc by animateColorAsState(if (lock.enabled) colors.primary else colors.surfaceContainerHigh, label = "disc")
                        Box(Modifier.size(48.dp).clip(CircleShape).background(disc), Alignment.Center) {
                            Crossfade(lock.enabled, label = "lock") {
                                Icon(if (it) Glyphs.Lock else Glyphs.Unlock, null, tint = if (it) colors.onPrimary else colors.onSurfaceVariant)
                            }
                        }
                        Column(Modifier.weight(1f).padding(horizontal = 16.dp)) {
                            Text(stringResource(R.string.lock_app), style = MaterialTheme.typography.titleMedium)
                            Text(stringResource(R.string.lock_how_note), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                        }
                        Switch(lock.enabled, null, enabled = secured)
                    }
                    if (!secured) {
                        Text(stringResource(R.string.lock_need_phone), color = colors.error)
                        TextButton({ runCatching { context.startActivity(Intent(Settings.ACTION_SECURITY_SETTINGS)) } }) {
                            Text(stringResource(R.string.lock_open_settings))
                        }
                    }
                    AnimatedVisibility(lock.enabled) {
                        Column {
                            HorizontalDivider(Modifier.padding(vertical = 12.dp), color = colors.outlineVariant)
                            Text(stringResource(R.string.lock_after), style = MaterialTheme.typography.titleSmall)
                            Row(
                                Modifier.fillMaxWidth().padding(top = 10.dp).clip(CircleShape)
                                    .background(colors.surfaceContainerHigh).padding(4.dp),
                            ) {
                                listOf(0 to R.string.lock_at_once, 60 to R.string.lock_one, 300 to R.string.lock_five).forEach { (seconds, label) ->
                                    val chosen = lock.delaySeconds == seconds
                                    Box(
                                        Modifier.weight(1f).height(40.dp).clip(CircleShape)
                                            .background(if (chosen) colors.primary else Color.Transparent)
                                            .selectable(chosen, role = Role.RadioButton) { lock.chooseDelay(seconds) },
                                        Alignment.Center,
                                    ) {
                                        Text(
                                            stringResource(label), color = if (chosen) colors.onPrimary else colors.onSurface,
                                            style = MaterialTheme.typography.labelLarge,
                                        )
                                    }
                                }
                            }
                            TextButton({ onClose(); lock.lockNow() }, Modifier.align(Alignment.CenterHorizontally).padding(top = 12.dp)) {
                                Icon(Glyphs.Lock, null, Modifier.size(18.dp))
                                Text(stringResource(R.string.lock_now), Modifier.padding(start = 8.dp))
                            }
                        }
                    }
                    Text(
                        stringResource(R.string.lock_note), Modifier.padding(top = 16.dp),
                        style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
