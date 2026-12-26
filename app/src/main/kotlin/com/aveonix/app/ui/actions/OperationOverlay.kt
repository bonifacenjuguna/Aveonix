package com.aveonix.app.ui.actions

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.material3.TextButton
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.aveonix.app.AveonixViewModel
import com.aveonix.app.Busy
import com.aveonix.app.Notice
import com.aveonix.app.OpKind
import com.aveonix.app.R
import com.aveonix.app.ui.icons.Glyphs
import com.aveonix.app.ui.video.VideoScreen
import com.aveonix.core.OpProblem

private class Shown(val id: Int, val text: String, val undo: (() -> Unit)?)

/** Progress, result messages and the delete question, above everything else. */
@Composable
fun OperationOverlay(model: AveonixViewModel, raised: Boolean) {
    val notice = model.notice
    val message = notice?.let { noticeText(it) }
    // Hand the text to local state first: clearing the notice must not cancel the snackbar.
    var pending by remember { mutableStateOf<Shown?>(null) }
    var count by remember { mutableStateOf(0) }
    val undoLabel = stringResource(R.string.undo)
    LaunchedEffect(notice) {
        if (message != null) {
            count++
            pending = Shown(count, message, (notice as? Notice.Finished)?.undo ?: (notice as? Notice.Undo)?.undo)
            model.noticeShown()
        }
    }
    Box(Modifier.fillMaxSize()) {
        QuickAccess(model)
        AudioPages(model)
        // Music starting while a video floats takes its place.
        LaunchedEffect(model.player.openRequest) { if (model.player.openRequest) model.video.close() }
        if (model.video.current == null) PlayerDock(model, Modifier.align(Alignment.BottomCenter))
        // Full screen lives in PlayerActivity; only the floating window is drawn here.
        if (model.video.floating) VideoScreen(model)
        val context = androidx.compose.ui.platform.LocalContext.current
        val path = model.video.current?.path
        androidx.lifecycle.compose.LifecycleResumeEffect(path, model.video.floating, model.lock.locked) {
            // While locked the player would close at once and wake this screen again, forever.
            if (path != null && !model.video.floating && !model.lock.locked) {
                // Back inside the app: the small system window becomes the in-app one.
                if (com.aveonix.app.PlayerActivity.pip) model.video.floating = true
                else context.startActivity(android.content.Intent(context, com.aveonix.app.PlayerActivity::class.java).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            onPauseOrDispose { }
        }
        model.busy?.let { busy ->
            BusyPill(busy, model.paused, model::togglePause, model::cancelOperation, Modifier.align(Alignment.Center))
        }
        EmberBurst(model.burst)
        FileCard(model)
        SetAsDialog(model)
        DeleteSheet(model)
        TrashScreen(model)
        ClashDialog(model)
        com.aveonix.app.ui.lock.VaultScreen(model)
        // Last, so a message is never hidden under a full page.
        pending?.let { shown ->
            // A new key for each message, so the same words twice still start afresh.
            key(shown.id) {
                Box(
                    Modifier.align(Alignment.BottomCenter).navigationBarsPadding()
                        // Lower still on a full page, which has no bottom bar to clear.
                        .padding(bottom = if (raised) 164.dp else if (model.collection != null && model.player.current == null) 24.dp else 88.dp),
                ) {
                    FlingToast(shown.text, if (shown.undo != null) undoLabel else null, { shown.undo?.invoke() }) {
                        if (pending?.id == shown.id) pending = null
                    }
                }
            }
        }
    }
}

@Composable
private fun BusyPill(busy: Busy, paused: Boolean, onPause: () -> Unit, onCancel: () -> Unit, modifier: Modifier) {
    val view = LocalView.current
    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
    Surface(
        modifier = modifier.padding(horizontal = 24.dp),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shadowElevation = 12.dp,
    ) {
        Row(Modifier.padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            LiquidOrb(busy.fraction, paused)
            Spacer(Modifier.width(12.dp))
            Column {
                val title = when (busy.kind) {
                    OpKind.COPY -> R.string.busy_copy
                    OpKind.MOVE -> R.string.busy_move
                    OpKind.DELETE -> R.string.busy_delete
                }
                Text(stringResource(title), style = MaterialTheme.typography.labelLarge)
                Text(stringResource(R.string.keep_open), style = MaterialTheme.typography.bodySmall)
            }
            if (busy.kind != OpKind.DELETE) com.aveonix.app.ui.IconAct(onPause, label = stringResource(if (paused) R.string.resume else R.string.pause))
            com.aveonix.app.ui.WordButton(onCancel, Glyphs.Close, stringResource(R.string.action_cancel))
        }
    }
}

@Composable
private fun noticeText(notice: Notice): String = when (notice) {
    is Notice.Text -> stringResource(notice.message)
    is Notice.Plain -> notice.message
    is Notice.Undo -> notice.message
    is Notice.Finished -> {
        val report = notice.report
        val plural = when (notice.kind) {
            OpKind.COPY -> R.plurals.done_copy
            OpKind.MOVE -> R.plurals.done_move
            OpKind.DELETE -> R.plurals.done_delete
        }
        val summary = pluralStringResource(plural, report.done, report.done)
        val reason = stringResource(
            when (report.problem) {
                OpProblem.MISSING -> R.string.problem_missing
                OpProblem.INTO_ITSELF -> R.string.problem_into_itself
                OpProblem.NO_SPACE -> R.string.problem_space
                else -> R.string.problem_failed
            },
        )
        when {
            report.cancelled -> stringResource(R.string.done_cancelled)
            report.failed > 0 -> stringResource(R.string.done_some_failed, summary, report.failed, reason)
            report.done == 0 && report.skipped > 0 -> stringResource(R.string.done_nothing)
            report.renamed > 0 -> stringResource(R.string.done_kept_both, summary)
            else -> summary
        }
    }
}

/**
 * The full-screen player is a screen of its own, so whatever its menus ask for has to be
 * drawn there too: the delete question, file details, progress and messages.
 */
@Composable
fun PlayerOverlay(model: AveonixViewModel) {
    val notice = model.notice
    val message = notice?.let { noticeText(it) }
    var pending by remember { mutableStateOf<Shown?>(null) }
    var count by remember { mutableStateOf(0) }
    val undoLabel = stringResource(R.string.undo)
    LaunchedEffect(notice) {
        if (message != null) {
            count++
            pending = Shown(count, message, (notice as? Notice.Finished)?.undo ?: (notice as? Notice.Undo)?.undo)
            model.noticeShown()
        }
    }
    Box(Modifier.fillMaxSize()) {
        model.busy?.let { BusyPill(it, model.paused, model::togglePause, model::cancelOperation, Modifier.align(Alignment.Center)) }
        DetailsSheet(model)
        DeleteSheet(model)
        androidx.activity.compose.BackHandler(enabled = model.confirmingDelete) { model.keepAfterAll() }
        pending?.let { shown ->
            key(shown.id) {
                Box(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 24.dp)) {
                    FlingToast(shown.text, if (shown.undo != null) undoLabel else null, { shown.undo?.invoke() }) {
                        if (pending?.id == shown.id) pending = null
                    }
                }
            }
        }
    }
}
