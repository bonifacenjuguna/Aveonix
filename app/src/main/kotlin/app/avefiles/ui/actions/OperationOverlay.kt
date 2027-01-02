package app.avefiles.ui.actions

import app.avefiles.ui.icons.Glyphs
import app.avefiles.PlayerActivity
import app.avefiles.coreWords
import app.avefiles.ui.lock.VaultScreen

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.avefiles.AveFilesViewModel
import app.avefiles.Notice
import app.avefiles.OpKind
import app.avefiles.R
import app.avefiles.ui.video.VideoScreen
import androidx.compose.ui.zIndex
import app.avefiles.core.OpProblem

private class Shown(val id: Int, val text: String, val icon: androidx.compose.ui.graphics.vector.ImageVector, val undo: (() -> Unit)?)

/** Progress, result messages and the delete question, above everything else. */
@Composable
fun OperationOverlay(model: AveFilesViewModel, raised: Boolean) {
    app.avefiles.AskToNotify(model.busy != null)
    val notice = model.notice
    val message = notice?.let { noticeText(it) }
    // Hand the text to local state first: clearing the notice must not cancel the snackbar.
    var pending by remember { mutableStateOf<Shown?>(null) }
    var count by remember { mutableStateOf(0) }
    val undoLabel = stringResource(R.string.undo)
    LaunchedEffect(notice) {
        if (message != null) {
            count++
            pending = Shown(count, message, noticeIcon(notice!!), (notice as? Notice.Finished)?.undo ?: (notice as? Notice.Undo)?.undo)
            model.noticeShown()
        }
    }
    Box(Modifier.fillMaxSize()) {
        if (model.tagsOpen) app.avefiles.ui.screens.TagsScreen(model)
        model.transfer?.let { preset ->
            androidx.compose.material3.Surface(Modifier.fillMaxSize()) {
                app.avefiles.ui.screens.TransferScreen(model, preset) { model.transfer = null }
            }
        }
        QuickAccess(model)
        AudioPages(model)
        // Music starting while a video floats takes its place.
        LaunchedEffect(model.player.openRequest) {
            if (model.player.takeOpenRequest()) {
                model.video.close()
                model.playerFull = true
            }
        }
        if (model.video.current == null) PlayerDock(model, Modifier.align(Alignment.BottomCenter))
        // Full screen lives in PlayerActivity; only the floating window is drawn here.
        // In Android's small window the video goes over everything else on this screen.
        val small = app.avefiles.ui.video.rememberPictureInPicture(androidx.activity.compose.LocalActivity.current as? androidx.activity.ComponentActivity)
        if (model.video.floating) Box(Modifier.fillMaxSize().zIndex(if (small) 1f else 0f)) { VideoScreen(model) }
        val host = androidx.activity.compose.LocalActivity.current
        val path = model.video.current?.path
        androidx.lifecycle.compose.LifecycleResumeEffect(path, model.video.floating, model.lock.locked) {
            // While locked the player would close at once and wake this screen again, forever.
            if (path != null && !model.video.floating && !model.lock.locked && !PlayerActivity.settling) {
                // Back inside the app: the small system window becomes the in-app one.
                if (PlayerActivity.pip) model.video.floating = true
                else host?.startActivity(android.content.Intent(host, PlayerActivity::class.java))
            }
            onPauseOrDispose { }
        }
        model.busy?.takeIf { it.kind != OpKind.DELETE || model.deletePanel }?.let { BusyView(it, model.paused, model::togglePause, model::cancelOperation) }
        FileCard(model)
        TagSheets(model)
        SetAsDialog(model)
        DeleteSheet(model)
        TrashScreen(model)
        ClashDialog(model)
        VaultScreen(model)
        Swallow(model.burst, model.burstCentre)
        // Last, so a message is never hidden under a full page.
        pending?.let { shown ->
            // A new key for each message, so the same words twice still start afresh.
            key(shown.id) {
                Box(
                    Modifier.align(Alignment.BottomCenter).navigationBarsPadding()
                        // Lower still on a full page, which has no bottom bar to clear.
                        .padding(bottom = if (raised) 164.dp else if (model.collection != null && model.player.current == null) 24.dp else 88.dp),
                ) {
                    FlingToast(shown.text, shown.icon, if (shown.undo != null) undoLabel else null, { shown.undo?.invoke() }) {
                        if (pending?.id == shown.id) pending = null
                    }
                }
            }
        }
    }
}

@Composable
private fun noticeText(notice: Notice): String = when (notice) {
    is Notice.Text -> stringResource(notice.message)
    is Notice.Plain -> coreWords(notice.message)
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
fun PlayerOverlay(model: AveFilesViewModel) {
    val notice = model.notice
    val message = notice?.let { noticeText(it) }
    var pending by remember { mutableStateOf<Shown?>(null) }
    var count by remember { mutableStateOf(0) }
    val undoLabel = stringResource(R.string.undo)
    LaunchedEffect(notice) {
        if (message != null) {
            count++
            pending = Shown(count, message, noticeIcon(notice!!), (notice as? Notice.Finished)?.undo ?: (notice as? Notice.Undo)?.undo)
            model.noticeShown()
        }
    }
    Box(Modifier.fillMaxSize()) {
        model.busy?.takeIf { it.kind != OpKind.DELETE || model.deletePanel }?.let { BusyView(it, model.paused, model::togglePause, model::cancelOperation) }
        DetailsSheet(model)
        TagSheets(model)
        DeleteSheet(model)
        NameSheet(model)
        model.zipping?.let { app.avefiles.ui.screens.MakeZipScreen(model, it) { model.zipping = null } }
        androidx.activity.compose.BackHandler(enabled = model.confirmingDelete) { model.keepAfterAll() }
        pending?.let { shown ->
            key(shown.id) {
                Box(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 24.dp)) {
                    FlingToast(shown.text, shown.icon, if (shown.undo != null) undoLabel else null, { shown.undo?.invoke() }) {
                        if (pending?.id == shown.id) pending = null
                    }
                }
            }
        }
    }
}

/** Each kind of message has its own mark, so none of them reads as an alarm. */
private fun noticeIcon(notice: Notice) = when (notice) {
    is Notice.Finished -> when {
        notice.report.cancelled || notice.report.failed > 0 -> Glyphs.Close
        notice.kind == OpKind.COPY -> Glyphs.Copy
        notice.kind == OpKind.MOVE -> Glyphs.Move
        else -> Glyphs.Trash
    }
    is Notice.Undo -> Glyphs.Rename
    is Notice.Plain -> if (notice.vault) Glyphs.Lock else Glyphs.Check
    is Notice.Text -> when (notice.message) {
        R.string.restored -> Glyphs.Undo
        R.string.removed_from_liked -> Glyphs.Star
        R.string.added_to_playlist -> Glyphs.Playlist
        R.string.edit_saved, R.string.frame_saved, R.string.set_as_allow -> Glyphs.Image
        R.string.problem_taken -> Glyphs.Rename
        R.string.repaired -> Glyphs.ShieldCheck
        R.string.vault_was_reset -> Glyphs.Lock
        R.string.storage_system_locked -> Glyphs.Info
        R.string.zip_only -> Glyphs.Archive
        R.string.no_app_for_file -> Glyphs.Open
        R.string.problem_failed, R.string.hide_failed, R.string.share_failed -> Glyphs.Close
        else -> Glyphs.Check
    }
}
