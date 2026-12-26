@file:OptIn(ExperimentalMaterial3Api::class)

package com.aveonix.app.ui.actions

import com.aveonix.app.ui.SeekBar
import com.aveonix.app.ui.fastScroll
import androidx.compose.foundation.lazy.rememberLazyListState
import com.aveonix.app.ui.Pick
import com.aveonix.app.ui.NowPlayingName
import android.text.format.Formatter
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.platform.LocalContext
import com.aveonix.app.VideoStore
import com.aveonix.app.ui.screens.Thumb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aveonix.app.AveonixViewModel
import com.aveonix.app.R
import com.aveonix.app.ui.icons.Glyphs
import com.aveonix.core.FileEntry
import java.io.File
import kotlin.math.roundToInt

sealed interface AudioPage {
    data object Playlists : AudioPage
    data class Playlist(val name: String) : AudioPage
    data object History : AudioPage
    data object Equalizer : AudioPage
    data object Watching : AudioPage
    data class AddTo(val paths: List<String>) : AudioPage
}

/** Full pages for playlists, history and sound. The floating player stays on top of them. */
@Composable
fun AudioPages(model: AveonixViewModel) {
    val page = model.audioPage ?: return
    val close = { model.audioPage = if (page is AudioPage.Playlist) AudioPage.Playlists else null }
    BackHandler(enabled = !model.playerFull, onBack = close)
    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.statusBarsPadding().navigationBarsPadding()) {
            Row(Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(close) { Icon(Glyphs.Back, stringResource(R.string.back_label)) }
                Text(
                    when (page) {
                        AudioPage.Playlists -> stringResource(R.string.playlists)
                        is AudioPage.Playlist -> page.name
                        AudioPage.History -> stringResource(R.string.history)
                        AudioPage.Equalizer -> stringResource(R.string.equalizer)
                        AudioPage.Watching -> stringResource(R.string.continue_watching)
                        is AudioPage.AddTo -> stringResource(R.string.add_to_playlist)
                    },
                    style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            when (page) {
                AudioPage.Playlists -> Playlists(model, false) { model.audioPage = AudioPage.Playlist(it) }
                is AudioPage.AddTo -> Playlists(model, true) {
                    model.player.library.add(it, page.paths)
                    model.audioPage = null
                    model.show(R.string.added_to_playlist)
                }
                is AudioPage.Playlist -> Songs(model, model.player.library.playlists[page.name].orEmpty(), page.name)
                AudioPage.History -> Songs(model, model.player.library.history, null)
                AudioPage.Equalizer -> SoundControls(model)
                AudioPage.Watching -> Watching(model)
            }
        }
    }
}

private val room = PaddingValues(start = 16.dp, end = 16.dp, bottom = 180.dp)

@Composable
private fun Playlists(model: AveonixViewModel, adding: Boolean, pick: (String) -> Unit) {
    val library = model.player.library
    val colors = MaterialTheme.colorScheme
    var name by remember { mutableStateOf("") }
    fun create() {
        if (name.isBlank()) return
        if (library.create(name)) name = "" else model.show(R.string.problem_taken)
    }
    OutlinedTextField(
        name, { name = it }, Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), singleLine = true,
        shape = CircleShape, placeholder = { Text(stringResource(R.string.playlist_name)) },
        leadingIcon = { Icon(Glyphs.Plus, null) },
        trailingIcon = { TextButton(::create, enabled = name.isNotBlank()) { Text(stringResource(R.string.create_label)) } },
    )
    val names = library.playlists.keys.sortedBy { it.lowercase() }
    if (names.isEmpty()) Empty(stringResource(R.string.no_playlists))
    val rows1 = rememberLazyListState()
    LazyColumn(Modifier.fastScroll(rows1), state = rows1, contentPadding = room, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(names, key = { it }) { list ->
            val paths = library.playlists[list].orEmpty()
            Row(
                Modifier.fillMaxWidth().clip(CircleShape).clickable { pick(list) }.padding(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Art(paths.firstOrNull(), Modifier.size(56.dp).clip(CircleShape))
                Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                    Text(list, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(pluralStringResource(R.plurals.song_count, paths.size, paths.size), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                }
                if (adding) Icon(Glyphs.Plus, null, Modifier.padding(12.dp))
                else IconButton(
                    { model.player.play(paths.map(::File).filter { it.isFile }.map(::song), 0) },
                    Modifier.background(colors.primaryContainer, CircleShape), enabled = paths.any { File(it).isFile },
                ) { Icon(Glyphs.Play, stringResource(R.string.play), Modifier.size(18.dp)) }
            }
        }
    }
}

private fun song(file: File) = FileEntry(file.name, file.path, false, file.length(), file.lastModified(), null)

/** The first song's cover, or headphones. */
@Composable
private fun Art(path: String?, modifier: Modifier) {
    val file = path?.let(::File)?.takeIf { it.isFile }
    if (file != null) Thumb(song(file), modifier)
    else Box(modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh), Alignment.Center) { Icon(Glyphs.Audio, null) }
}

@Composable
private fun Empty(text: String) {
    Column(Modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(Glyphs.Audio, null, Modifier.size(56.dp), tint = MaterialTheme.colorScheme.outline)
        Text(text, Modifier.padding(top = 12.dp), textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** A playlist when [list] is named, otherwise the history. */
@Composable
private fun Songs(model: AveonixViewModel, paths: List<String>, list: String?) {
    val library = model.player.library
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val songs = remember(paths, model.revision) { paths.map(::File).filter { it.isFile }.map(::song) }
    var renaming by remember { mutableStateOf<String?>(null) }
    var sure by remember { mutableStateOf(false) }
    var manage by remember { mutableStateOf(false) }

    // The header card: cover, how much is here, and the two ways to play it.
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Art(songs.firstOrNull()?.path, Modifier.size(72.dp).clip(RoundedCornerShape(18.dp)))
            Column(Modifier.weight(1f).padding(start = 14.dp)) {
                Text(pluralStringResource(R.plurals.song_count, songs.size, songs.size), style = MaterialTheme.typography.titleMedium)
                Text(Formatter.formatFileSize(context, songs.sumOf { it.size }), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
            Box {
                IconButton({ manage = true }) { Icon(Glyphs.More, stringResource(R.string.more_label)) }
                DropdownMenu(manage, { manage = false }) {
                    if (list != null) {
                        DropdownMenuItem({ Text(stringResource(R.string.action_rename)) }, { manage = false; renaming = list }, leadingIcon = { Icon(Glyphs.Rename, null) })
                        DropdownMenuItem({ Text(stringResource(R.string.delete_label)) }, { manage = false; sure = true }, leadingIcon = { Icon(Glyphs.Trash, null) })
                    } else {
                        DropdownMenuItem({ Text(stringResource(R.string.clear_history)) }, { manage = false; library.clearHistory() }, leadingIcon = { Icon(Glyphs.Trash, null) })
                    }
                }
            }
        }
        Row(Modifier.padding(top = 12.dp), Arrangement.spacedBy(10.dp)) {
            Button({ model.player.play(songs, 0) }, Modifier.weight(1f), enabled = songs.isNotEmpty()) {
                Icon(Glyphs.Play, null, Modifier.size(16.dp))
                Text(stringResource(R.string.play_all), Modifier.padding(start = 8.dp))
            }
            FilledTonalButton({ model.player.play(songs.shuffled(), 0) }, Modifier.weight(1f), enabled = songs.isNotEmpty()) {
                Icon(Glyphs.Shuffle, null, Modifier.size(16.dp))
                Text(stringResource(R.string.shuffle), Modifier.padding(start = 8.dp))
            }
        }
    }
    if (list != null) renaming?.let { typed ->
        OutlinedTextField(
            typed, { renaming = it }, Modifier.fillMaxWidth().padding(horizontal = 16.dp), singleLine = true, shape = CircleShape,
            trailingIcon = {
                TextButton({
                    if (library.rename(list, typed)) model.audioPage = AudioPage.Playlist(typed.trim())
                    else model.show(R.string.problem_taken)
                }) { Text(stringResource(R.string.action_rename)) }
            },
        )
    }
    if (list != null && sure) AlertDialog(
        onDismissRequest = { sure = false },
        title = { Text("Delete playlist?") },
        text = { Text("The songs stay on your phone.") },
        confirmButton = {
            TextButton({
                library.delete(list)
                model.audioPage = AudioPage.Playlists
            }) { Text(stringResource(R.string.delete_label)) }
        },
        dismissButton = { TextButton({ sure = false }) { Text(stringResource(R.string.action_cancel)) } },
    )
    if (songs.isEmpty()) Empty(stringResource(R.string.nothing_yet))
    val rows2 = rememberLazyListState()
    LazyColumn(Modifier.fastScroll(rows2), state = rows2, contentPadding = room) {
        itemsIndexed(songs, key = { _, s -> s.path }) { i, song ->
            var more by remember { mutableStateOf(false) }
            val now = model.player.current?.path == song.path
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).clickable { model.player.play(songs, i) }.padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Thumb(song, Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)))
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    if (now) NowPlayingName(song.name, Modifier.fillMaxWidth())
                    else Text(song.name, maxLines = 1, overflow = TextOverflow.MiddleEllipsis)
                    com.aveonix.app.ui.screens.DeviceTag(song.path)
                    Text(Formatter.formatShortFileSize(context, song.size), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                }
                Box {
                    IconButton({ more = true }) { Icon(Glyphs.More, stringResource(R.string.more_label)) }
                    DropdownMenu(more, { more = false }) {
                        @Composable
                        fun item(label: Int, icon: ImageVector, act: () -> Unit) =
                            DropdownMenuItem({ Text(stringResource(label)) }, { more = false; act() }, leadingIcon = { Icon(icon, null) })
                        item(R.string.play_next, Glyphs.NextLine) { model.player.playNext(listOf(song)) }
                        item(R.string.add_to_playlist, Glyphs.Plus) { model.audioPage = AudioPage.AddTo(listOf(song.path)) }
                        item(R.string.edit_audio, Glyphs.Scissors) { model.audioEdit = song.path }
                        if (list != null) {
                            item(R.string.move_up, Glyphs.Sort) { library.moveUp(list, song.path) }
                            item(R.string.remove_label, Glyphs.Close) { library.remove(list, song.path) }
                        }
                        item(R.string.move_to_vault, Glyphs.Lock) { model.moveToVault(listOf(song.path)) }
                    }
                }
            }
        }
    }
}

@Composable
fun SoundControls(model: AveonixViewModel, withSpeed: Boolean = true, padding: PaddingValues = room) {
    val player = model.player
    val sound = player.sound
    LazyColumn(contentPadding = padding, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        // First, and never greyed: the booster works with the equaliser off.
        if (sound.hasBoost) item {
            Level(stringResource(R.string.extra_volume), "+${sound.boost / 100} dB", sound.boost.toFloat(), 0f..com.aveonix.app.MOST_BOOST.toFloat()) { sound.boostTo(it.roundToInt()) }
            Text(stringResource(R.string.loud_warning), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (withSpeed) item {
            Level(stringResource(R.string.speed), "${player.speed}x", player.speed, 0.5f..2f) { player.changeSpeed((it * 20).roundToInt() / 20f) }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.equalizer), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                Switch(sound.on, sound::turn, enabled = sound.hasEqualizer)
            }
            if (!sound.hasEqualizer) Text(stringResource(R.string.no_equalizer))
            // Opens already scrolled to the one in use.
            val row = rememberLazyListState(sound.chosen.coerceAtLeast(0))
            LazyRow(state = row, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                itemsIndexed(sound.presets) { i, preset -> Pick(sound.chosen == i, preset) { sound.preset(i) } }
                if (sound.chosen < 0) item { Pick(true, "Custom") {} }
            }
        }
        itemsIndexed(sound.levels) { i, level ->
            val hz = sound.frequencies[i]
            Level(
                if (hz >= 1000) "${hz / 1000f} kHz" else "$hz Hz", "${if (level > 0) "+" else ""}${level / 100} dB",
                level.toFloat(), sound.lowest.toFloat()..sound.highest.toFloat(), sound.on,
            ) { sound.band(i, it.roundToInt()) }
        }
        if (sound.hasBass) item {
            Level(stringResource(R.string.bass), "${sound.bass / 10}%", sound.bass.toFloat(), 0f..1000f, sound.on) { sound.bassTo(it.roundToInt()) }
        }
    }
}

/** One band on one line: name, bar, reading. */
@Composable
private fun Level(
    name: String, reading: String, value: Float, range: ClosedFloatingPointRange<Float>,
    enabled: Boolean = true, change: (Float) -> Unit,
) {
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
        Text(name, Modifier.width(92.dp), maxLines = 2, style = MaterialTheme.typography.bodyLarge)
        SeekBar(value, change, Modifier.weight(1f), range, enabled = enabled)
        Text(reading, Modifier.width(60.dp), maxLines = 1, textAlign = TextAlign.End, style = MaterialTheme.typography.bodyMedium)
    }
}

/** Recently watched videos, newest first; thumbnails carry the progress bar. */
@Composable
private fun Watching(model: AveonixViewModel) {
    val store = VideoStore.get(LocalContext.current)
    val videos = remember(store.history, model.revision) {
        store.history.map(::File).filter { it.isFile }.map { FileEntry(it.name, it.path, false, it.length(), it.lastModified(), null) }
    }
    if (videos.isNotEmpty()) TextButton(store::clearHistory, Modifier.padding(horizontal = 8.dp)) { Text(stringResource(R.string.clear_history)) }
    else Text(stringResource(R.string.nothing_yet), Modifier.padding(16.dp))
    val scroll = rememberLazyListState()
    LazyColumn(Modifier.fastScroll(scroll), state = scroll, contentPadding = room) {
        itemsIndexed(videos, key = { _, v -> v.path }) { i, item ->
            Row(Modifier.fillMaxWidth().clickable { model.video.open(videos, i) }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Thumb(item, Modifier.size(112.dp, 64.dp).clip(RoundedCornerShape(12.dp)))
                Text(item.name, Modifier.weight(1f).padding(start = 12.dp), maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
