package com.aveonix.app.ui.actions

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.material3.TextButton
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarResult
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
import com.aveonix.core.OpProblem

/** Progress, result messages and the delete question, above everything else. */
@Composable
fun OperationOverlay(model: AveonixViewModel, raised: Boolean) {
    val snackbar = remember { SnackbarHostState() }
    val notice = model.notice
    val message = notice?.let { noticeText(it) }
    // Hand the text to local state first: clearing the notice must not cancel the snackbar.
    var pending by remember { mutableStateOf<String?>(null) }
    var undo by remember { mutableStateOf<(() -> Unit)?>(null) }
    val undoLabel = stringResource(R.string.undo)
    LaunchedEffect(notice) {
        if (message != null) {
            undo = (notice as? Notice.Finished)?.undo
            pending = message
            model.noticeShown()
        }
    }
    LaunchedEffect(pending) {
        pending?.let {
            val result = snackbar.showSnackbar(
                it, actionLabel = if (undo != null) undoLabel else null, duration = SnackbarDuration.Long,
            )
            if (result == SnackbarResult.ActionPerformed) undo?.invoke()
            pending = null
        }
    }
    Box(Modifier.fillMaxSize()) {
        QuickAccess(model)
        PlayerDock(model.player, Modifier.align(Alignment.BottomCenter))
        model.busy?.let { busy ->
            BusyPill(busy, model.paused, model::togglePause, model::cancelOperation, Modifier.align(Alignment.TopCenter))
        }
        SnackbarHost(
            snackbar,
            Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = if (raised) 180.dp else 100.dp),
        ) { FlingToast(it) }
        EmberBurst(model.burst)
        DeleteSheet(model)
        TrashScreen(model)
        ClashDialog(model)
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
        modifier = modifier.statusBarsPadding().padding(top = 8.dp),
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
            if (busy.kind != OpKind.DELETE) TextButton(onPause) {
                Text(stringResource(if (paused) R.string.resume else R.string.pause))
            }
            IconButton(onClick = onCancel) {
                Icon(Glyphs.Close, contentDescription = stringResource(R.string.action_cancel))
            }
        }
    }
}

@Composable
private fun noticeText(notice: Notice): String = when (notice) {
    is Notice.Text -> stringResource(notice.message)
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
