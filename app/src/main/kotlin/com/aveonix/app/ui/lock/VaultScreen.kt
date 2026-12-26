package com.aveonix.app.ui.lock

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LifecycleEventEffect
import com.aveonix.app.AveonixViewModel
import com.aveonix.app.R
import com.aveonix.app.VaultPage
import com.aveonix.app.data.Unlock
import com.aveonix.app.ui.actions.HoldButton
import com.aveonix.app.ui.icons.Glyphs
import com.aveonix.core.VaultSecret
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Flat full pages: no cards, one thing to do on each. */
@Composable
fun VaultScreen(model: AveonixViewModel) {
    val page = model.vaultPage ?: return
    val close = { model.vaultPage = null }
    // Leaving the app closes the vault.
    // Some phones stop the app while their own unlock screen is up; that is not leaving.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { if (!model.lock.confirming) close() }
    DisposableEffect(Unit) { onDispose { model.vault.lock() } }
    BackHandler(onBack = close)

    Surface(Modifier.fillMaxSize()) {
        Box(Modifier.safeDrawingPadding().imePadding()) {
            when {
                page == VaultPage.RESET -> Door("Reset vault", close) { Reset(model) }
                model.vault.isOpen -> VaultContents(model, close)
                else -> Door("Vault", close) { Enter(model) }
            }
        }
    }
}

@Composable
internal fun VaultBar(title: String, back: () -> Unit, subtitle: String? = null, actions: @Composable RowScope.() -> Unit = {}) {
    Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        com.aveonix.app.ui.WordButton(back, Glyphs.Back, stringResource(R.string.back))
        Column(Modifier.weight(1f).padding(start = 8.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge, maxLines = 1)
            subtitle?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1) }
        }
        actions()
    }
}

/** The centred, scrolling layout of the pages before the vault is open. */
@Composable
internal fun Door(title: String, back: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize()) {
        VaultBar(title, back)
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 28.dp, vertical = 16.dp),
            Arrangement.spacedBy(16.dp), Alignment.CenterHorizontally, content,
        )
    }
}

@Composable
private fun ColumnScope.Enter(model: AveonixViewModel) {
    val vault = model.vault
    var creating by remember { mutableStateOf(false) }
    val exists = remember { vault.store.exists }
    val scope = rememberCoroutineScope()
    var password by remember { mutableStateOf("") }
    var again by remember { mutableStateOf("") }
    var show by remember { mutableStateOf(false) }
    var wrong by remember { mutableStateOf(false) }
    var working by remember { mutableStateOf(false) }
    var wait by remember { mutableIntStateOf(vault.store.waitLeft()) }
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val waiting = vault.waiting.size

    LaunchedEffect(wait > 0) {
        while (wait > 0) {
            delay(1000)
            wait = vault.store.waitLeft()
        }
    }

    if (exists) {
        Hero(
            Glyphs.Lock, "Vault is locked",
            if (waiting > 0) "Type your password to move $waiting selected ${if (waiting == 1) "item" else "items"} in."
            else "Type your password to open it.",
        )
        fun open() {
            if (working || wait > 0 || !VaultSecret.fits(password)) return
            working = true
            scope.launch {
                val result = withContext(Dispatchers.Default) { vault.store.unlock(password) }
                working = false
                password = ""
                when (result) {
                    is Unlock.Open -> vault.unlocked(result.key)
                    is Unlock.Wait -> wait = result.seconds
                    Unlock.Wrong -> wrong = true
                }
            }
        }
        Secret(password, "Password", show, { show = !show }, ::open) { password = it; wrong = false }
        if (wait > 0) Text("Too many wrong tries. Wait $wait s", color = MaterialTheme.colorScheme.error)
        else if (wrong) Text("That password is not right", color = MaterialTheme.colorScheme.error)
        Button(::open, Modifier.fillMaxWidth().height(54.dp), enabled = !working && wait == 0 && VaultSecret.fits(password)) {
            if (working) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp) else Text("Unlock")
        }
    } else if (!creating) {
        Hero(Glyphs.Lock, "A private place", "For the files only you should open.")
        Spacer(Modifier.height(8.dp))
        Point(Glyphs.Lock, "Its own password", "${VaultSecret.MIN} to ${VaultSecret.MAX} characters. Numbers, letters, symbols: any mix you like. Longer is safer.")
        Point(Glyphs.Info, "No way to recover it", "If you forget it, the vault can only be reset, and what is inside is lost.")
        Point(Glyphs.Trash, "Tied to this app", "Uninstalling Aveonix or clearing its data removes everything in the vault.")
        Button({ creating = true }, Modifier.fillMaxWidth().padding(top = 16.dp).height(54.dp)) { Text("Set up vault") }
    } else {
        Hero(Glyphs.Lock, "Create a password", "Remember it well. It cannot be recovered.")
        Secret(password, "Password", show, { show = !show }) { password = it }
        Secret(again, "Type it again", show, { show = !show }) { again = it }
        Text(lengthHint(password, again), style = MaterialTheme.typography.bodySmall, color = muted)
        Button(
            {
                working = true
                scope.launch {
                    val key = withContext(Dispatchers.Default) { vault.store.create(password) }
                    password = ""
                    again = ""
                    vault.unlocked(key)
                }
            },
            Modifier.fillMaxWidth().height(54.dp),
            enabled = !working && VaultSecret.fits(password) && password == again,
        ) { Text("Create vault") }
    }
}

internal fun lengthHint(password: String, again: String) =
    if (again.isNotEmpty() && again != password) "The two do not match yet"
    else "${password.length} characters (${VaultSecret.MIN} to ${VaultSecret.MAX})"

/** Reached only from Settings: explain, prove it is the phone's owner, then hold. */
@Composable
private fun ColumnScope.Reset(model: AveonixViewModel) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val secured = remember { phoneIsSecured(context) }
    var proved by remember { mutableStateOf(false) }
    val unlock = rememberPhoneUnlock { passed ->
        model.lock.confirming = false
        if (passed) proved = true
        // Left the app instead of answering: close and lock, as leaving normally would.
        else if ((activity as? LifecycleOwner)?.lifecycle?.currentState?.isAtLeast(Lifecycle.State.STARTED) == false) {
            model.vaultPage = null
            model.lock.lockNow()
        }
    }
    DisposableEffect(Unit) { onDispose { model.lock.confirming = false } }

    if (!proved) {
        Hero(Glyphs.Trash, "Start over?", "Reset is for a forgotten password, or for a fresh start.")
        Point(Glyphs.Trash, "Everything inside is erased", "It does not go to Trash and cannot be brought back.")
        Point(Glyphs.Lock, "The password is removed", "You set a new one the next time you open the vault.")
        Button(
            {
                if (secured) {
                    model.lock.confirming = true
                    unlock()
                } else proved = true
            },
            Modifier.fillMaxWidth().padding(top = 16.dp).height(54.dp),
        ) {
            Icon(Glyphs.Fingerprint, null, Modifier.size(20.dp))
            Text(if (secured) "Verify it is you" else "Continue", Modifier.padding(start = 10.dp))
        }
    } else {
        Hero(Glyphs.Trash, "Last step", "Hold the button to erase the vault. Let go to stop.")
        HoldButton("Hold to reset", Modifier.fillMaxWidth()) {
            model.vault.store.reset()
            model.vaultPage = null
            model.show(R.string.vault_was_reset)
        }
    }
    com.aveonix.app.ui.IconAct({ model.vaultPage = null }, label = stringResource(R.string.action_cancel))
}

@Composable
internal fun Hero(icon: ImageVector, title: String, body: String) {
    Box(Modifier.size(88.dp).background(MaterialTheme.colorScheme.surfaceContainerHigh, CircleShape), Alignment.Center) {
        Icon(icon, null, Modifier.size(38.dp))
    }
    Text(title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
    Text(body, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
}

@Composable
private fun Point(icon: ImageVector, title: String, body: String) {
    Row(Modifier.fillMaxWidth()) {
        Icon(icon, null, Modifier.padding(top = 2.dp).size(22.dp))
        Column(Modifier.padding(start = 18.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
internal fun Secret(value: String, label: String, show: Boolean, toggle: () -> Unit, done: (() -> Unit)? = null, change: (String) -> Unit) {
    OutlinedTextField(
        value, { if (it.length <= VaultSecret.MAX) change(it) }, Modifier.fillMaxWidth(), singleLine = true,
        shape = CircleShape, placeholder = { Text(label) },
        visualTransformation = if (show) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Password, autoCorrectEnabled = false,
            imeAction = if (done != null) ImeAction.Done else ImeAction.Default,
        ),
        keyboardActions = if (done != null) KeyboardActions(onDone = { done() }) else KeyboardActions.Default,
        trailingIcon = {
            com.aveonix.app.ui.WordButton(toggle, if (show) Glyphs.EyeOff else Glyphs.Eye, if (show) "Hide password" else "Show password", modifier = Modifier.padding(end = 4.dp))
        },
    )
}
