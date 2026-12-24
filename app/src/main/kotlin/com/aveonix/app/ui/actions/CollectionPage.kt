package com.aveonix.app.ui.actions

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aveonix.app.AveonixViewModel
import com.aveonix.app.R
import com.aveonix.app.data.openWithAnotherApp
import com.aveonix.app.ui.screens.GridCell
import com.aveonix.app.ui.screens.Thumb
import com.aveonix.app.ui.theme.Motion
import com.aveonix.core.FileEntry
import com.aveonix.core.FileKind
import java.io.File

/** A real page: its own header, search and actions, and Back leaves it. */
@Composable
fun CollectionPage(model: AveonixViewModel) {
    var last by remember { mutableStateOf<Pair<Int, List<FileEntry>>?>(null) }
    model.collection?.let { last = it }
    BackHandler(enabled = model.collection != null) { model.collection = null }
    AnimatedVisibility(
        model.collection != null,
        enter = scaleIn(Motion.smooth(), 0.85f, TransformOrigin(0.5f, 0.7f)) + fadeIn(Motion.quick()),
        exit = scaleOut(Motion.quick(), 0.9f) + fadeOut(Motion.quick()),
    ) {
        val (title, all) = last ?: return@AnimatedVisibility
        val context = LocalContext.current
        var query by remember(title) { mutableStateOf("") }
        val entries = all.filter { it.name.contains(query.trim(), ignoreCase = true) }
        val songs = entries.filter { it.kind == FileKind.AUDIO }
        val visual = all.isNotEmpty() && all.all { it.kind == FileKind.IMAGE || it.kind == FileKind.VIDEO }

        fun open(entry: FileEntry) {
            when {
                entry.isFolder -> model.volumes.firstOrNull { entry.path.startsWith(it.path) }?.let {
                    model.collection = null
                    model.browse(it.path, entry.path)
                }
                entry.kind == FileKind.AUDIO -> model.player.play(songs, songs.indexOf(entry))
                entry.kind == FileKind.IMAGE || entry.kind == FileKind.VIDEO -> {
                    val same = entries.filter { it.kind == entry.kind }
                    model.preview = same to same.indexOf(entry)
                }
                !openWithAnotherApp(context, entry) -> model.show(R.string.no_app_for_file)
            }
        }

        // The Surface also stops touches reaching the screen underneath.
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.statusBarsPadding().padding(horizontal = 12.dp)) {
                TextButton({ model.collection = null }) { Text(stringResource(R.string.back)) }
                Text(stringResource(title), style = MaterialTheme.typography.displaySmall)
                OutlinedTextField(
                    query, { query = it }, Modifier.fillMaxWidth().padding(vertical = 8.dp), singleLine = true,
                    shape = RoundedCornerShape(16.dp), placeholder = { Text(stringResource(R.string.search_hint)) },
                )
                if (songs.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button({ model.player.play(songs, 0) }) { Text(stringResource(R.string.play_all)) }
                    OutlinedButton({ model.player.play(songs.shuffled(), 0) }) { Text(stringResource(R.string.shuffle)) }
                }
                if (model.pageLoading) LinearProgressIndicator(Modifier.fillMaxWidth())
                else if (entries.isEmpty()) Text(stringResource(R.string.nothing_yet))
                LazyVerticalGrid(
                    GridCells.Fixed(if (visual) 3 else 1),
                    contentPadding = PaddingValues(top = 8.dp, bottom = 200.dp),
                ) {
                    items(entries, key = { it.path }) { entry ->
                        if (visual) {
                            GridCell(entry, false, Modifier.animateItem(), { open(entry) }, { model.details = entry.path })
                        } else {
                            ListItem(
                                modifier = Modifier.animateItem().clickable { open(entry) },
                                leadingContent = { Thumb(entry, Modifier.size(48.dp).clip(RoundedCornerShape(12.dp))) },
                                headlineContent = { Text(entry.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                supportingContent = { Text(File(entry.path).parentFile?.name.orEmpty()) },
                                trailingContent = { TextButton({ model.details = entry.path }) { Text(stringResource(R.string.info)) } },
                            )
                        }
                    }
                }
            }
        }
    }
}
