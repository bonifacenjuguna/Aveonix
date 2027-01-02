package app.avefiles.ui.lock

import app.avefiles.ui.IconAct
import app.avefiles.ui.WordButton

import androidx.compose.ui.res.pluralStringResource
import androidx.activity.compose.BackHandler
import androidx.compose.ui.res.pluralStringResource
import androidx.activity.compose.LocalActivity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.foundation.background
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.foundation.layout.*
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.material3.*
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.runtime.*
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.pluralStringResource
import androidx.lifecycle.Lifecycle
import androidx.compose.ui.res.pluralStringResource
import androidx.lifecycle.LifecycleOwner
import androidx.compose.ui.res.pluralStringResource
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.compose.ui.res.pluralStringResource
import app.avefiles.AveFilesViewModel
import androidx.compose.ui.res.pluralStringResource
import app.avefiles.R
import androidx.compose.ui.res.pluralStringResource
import app.avefiles.VaultPage
import androidx.compose.ui.res.pluralStringResource
import app.avefiles.data.Unlock
import androidx.compose.ui.res.pluralStringResource
import app.avefiles.ui.actions.HoldButton
import androidx.compose.ui.res.pluralStringResource
import app.avefiles.ui.icons.Glyphs
import androidx.compose.ui.res.pluralStringResource
import app.avefiles.core.VaultSecret
import androidx.compose.ui.res.pluralStringResource
import kotlinx.coroutines.Dispatchers
import androidx.compose.ui.res.pluralStringResource
import kotlinx.coroutines.delay
import androidx.compose.ui.res.pluralStringResource
import kotlinx.coroutines.launch
import androidx.compose.ui.res.pluralStringResource
import kotlinx.coroutines.withContext

/** Flat full pages: no cards, one thing to do on each. */
@Composable
fun VaultScreen(model: AveFilesViewModel) {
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
                page == VaultPage.RESET -> Door(stringResource(R.string.vault_reset), close) { Reset(model) }
                model.vault.isOpen -> VaultContents(model, close)
                else -> Door(stringResource(R.string.s_72_vault), close) { Enter(model) }
            }
        }
    }
}

@Composable
internal fun VaultBar(title: String, back: () -> Unit, subtitle: String? = null, actions: @Composable RowScope.() -> Unit = {}) {
    Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        WordButton(back, Glyphs.Back, stringResource(R.string.back))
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
private fun ColumnScope.Enter(model: AveFilesViewModel) {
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
    val context = LocalContext.current
    val activity = LocalActivity.current
    val secured = phoneIsSecured(context)
    val prove = rememberPhoneUnlock { passed ->
        model.lock.confirming = false
        if (passed) creating = true
        else if ((activity as? LifecycleOwner)?.lifecycle?.currentState?.isAtLeast(Lifecycle.State.STARTED) == false) {
            model.vaultPage = null
            model.lock.lockNow()
        }
    }
    DisposableEffect(Unit) { onDispose { model.lock.confirming = false } }

    LaunchedEffect(wait > 0) {
        while (wait > 0) {
            delay(1000)
            wait = vault.store.waitLeft()
        }
    }

    if (exists) {
        Hero(
            Glyphs.Lock, stringResource(R.string.vault_locked),
            if (waiting > 0) pluralStringResource(R.plurals.vault_type_move, waiting, waiting)
            else stringResource(R.string.vault_type_open),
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
        Secret(password, stringResource(R.string.vault_password), show, { show = !show }, ::open) { password = it; wrong = false }
        if (wait > 0) Text(stringResource(R.string.vault_wait, wait), color = MaterialTheme.colorScheme.error)
        else if (wrong) Text(stringResource(R.string.ui_that_password_is_not_right), color = MaterialTheme.colorScheme.error)
        Button(::open, Modifier.fillMaxWidth().height(54.dp), enabled = !working && wait == 0 && VaultSecret.fits(password)) {
            if (working) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp) else Text(stringResource(R.string.ui_unlock))
        }
    } else if (!creating) {
        Hero(Glyphs.Lock, stringResource(R.string.vault_private), stringResource(R.string.vault_private_body))
        Spacer(Modifier.height(8.dp))
        Point(Glyphs.Lock, stringResource(R.string.vault_own), stringResource(R.string.vault_rules, VaultSecret.MIN, VaultSecret.MAX))
        Point(Glyphs.Info, stringResource(R.string.vault_no_recover), stringResource(R.string.vault_no_recover_body))
        Point(Glyphs.Trash, stringResource(R.string.vault_tied), stringResource(R.string.vault_tied_body))
        if (!secured) Text(stringResource(R.string.vault_need_phone), color = muted, textAlign = TextAlign.Center)
        Button(
            { model.lock.confirming = true; prove() },
            Modifier.fillMaxWidth().padding(top = 16.dp).height(54.dp), enabled = secured,
        ) {
            Icon(Glyphs.Fingerprint, null, Modifier.size(20.dp))
            Text(stringResource(R.string.ui_set_up_vault), Modifier.padding(start = 10.dp))
        }
    } else {
        Hero(Glyphs.Lock, stringResource(R.string.vault_create_pw), stringResource(R.string.vault_remember))
        Secret(password, stringResource(R.string.vault_password), show, { show = !show }) { password = it }
        Secret(again, stringResource(R.string.vault_again), show, { show = !show }) { again = it }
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
        ) { Text(stringResource(R.string.ui_create_vault)) }
    }
}

@Composable
internal fun lengthHint(password: String, again: String) =
    if (again.isNotEmpty() && again != password) stringResource(R.string.vault_mismatch)
    else stringResource(R.string.vault_length, password.length, VaultSecret.MIN, VaultSecret.MAX)

/** Reached only from Settings: explain, prove it is the phone's owner, then hold. */
@Composable
private fun ColumnScope.Reset(model: AveFilesViewModel) {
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
        Hero(Glyphs.Trash, stringResource(R.string.vault_start_over), stringResource(R.string.vault_start_body))
        Point(Glyphs.Trash, stringResource(R.string.vault_erased), stringResource(R.string.vault_erased_body))
        Point(Glyphs.Lock, stringResource(R.string.vault_removed), stringResource(R.string.vault_removed_body))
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
            Text(if (secured) stringResource(R.string.vault_verify) else stringResource(R.string.vault_continue), Modifier.padding(start = 10.dp))
        }
    } else {
        Hero(Glyphs.Trash, stringResource(R.string.vault_last), stringResource(R.string.vault_last_body))
        HoldButton(stringResource(R.string.vault_hold), Modifier.fillMaxWidth()) {
            model.vault.store.reset()
            model.vaultPage = null
            model.show(R.string.vault_was_reset)
        }
    }
    IconAct({ model.vaultPage = null }, label = stringResource(R.string.action_cancel))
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
internal fun Secret(value: String, label: String, show: Boolean, toggle: (() -> Unit)?, done: (() -> Unit)? = null, change: (String) -> Unit) {
    OutlinedTextField(
        value, { if (it.length <= VaultSecret.MAX) change(it) }, Modifier.fillMaxWidth(), singleLine = true,
        shape = CircleShape, placeholder = { Text(label) },
        visualTransformation = if (show) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Password, autoCorrectEnabled = false,
            imeAction = if (done != null) ImeAction.Done else ImeAction.Default,
        ),
        keyboardActions = if (done != null) KeyboardActions(onDone = { done() }) else KeyboardActions.Default,
        trailingIcon = if (toggle == null) null else ({
            androidx.compose.material3.IconButton(toggle, Modifier.padding(end = 4.dp)) {
                androidx.compose.material3.Icon(if (show) Glyphs.EyeOff else Glyphs.Eye, if (show) stringResource(R.string.vault_hide_pw) else stringResource(R.string.vault_show_pw))
            }
        }),
    )
}
