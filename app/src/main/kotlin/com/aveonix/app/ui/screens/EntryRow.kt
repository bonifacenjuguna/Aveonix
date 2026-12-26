package com.aveonix.app.ui.screens

import kotlinx.coroutines.isActive
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aveonix.app.R
import com.aveonix.app.ui.NowPlayingName
import com.aveonix.app.ui.SelectMark
import com.aveonix.app.ui.SelectionWash
import com.aveonix.app.ui.theme.Motion
import com.aveonix.app.ui.theme.kindTint
import com.aveonix.core.FileEntry
import com.aveonix.core.Format
import java.text.DateFormat
import java.util.Date

/**
 * One file or folder. Selected rows lift; a row under the carry stack grows and
 * is outlined; rows being carried fade back.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun EntryRow(
    entry: FileEntry,
    selected: Boolean,
    target: Boolean,
    carried: Boolean,
    onClick: (LayoutCoordinates?) -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    playing: Boolean = false,
    size: String? = null,
) {
    var coordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(20.dp)
    val tint = kindTint(entry.kind)
    val lift by animateFloatAsState(
        targetValue = if (target) 1.04f else if (selected) 0.97f else 1f,
        animationSpec = Motion.playful(),
        label = "lift",
    )

    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 68.dp)
            .graphicsLayer {
                scaleX = lift
                scaleY = lift
                alpha = if (carried) 0.4f else 1f
            }
            .onGloballyPositioned { coordinates = it }
            .clip(shape)
            .background(if (selected) SelectionWash else if (target) colors.secondaryContainer else Color.Transparent)
            .border(2.dp, if (target) colors.primary else Color.Transparent, shape)
            .combinedClickable(
                onClick = { onClick(coordinates?.takeIf { it.isAttached }) },
                onLongClick = onLongClick,
                onLongClickLabel = stringResource(R.string.action_select),
            )
            .semantics { this.selected = selected }
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Box(
                Modifier.size(52.dp).clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center,
            ) {
                Thumb(entry, Modifier.fillMaxSize())
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            if (playing) NowPlayingName(entry.name, Modifier.fillMaxWidth())
            else Text(entry.name, maxLines = 2, overflow = TextOverflow.Ellipsis)
            com.aveonix.app.ui.screens.DeviceTag(entry.path)
            Text(
                listOfNotNull(size, details(entry)).joinToString("  ·  "),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                maxLines = 1,
            )
        }
        if (selected) SelectMark(true)
    }
}

@Composable
private fun details(entry: FileEntry): String {
    val first = if (!entry.isFolder) {
        Format.size(entry.size)
    } else {
        when (val count = entry.childCount) {
            null -> stringResource(R.string.restricted)
            0 -> stringResource(R.string.item_count_zero)
            else -> pluralStringResource(R.plurals.item_count, count, count)
        }
    }
    if (entry.modified <= 0L) return first
    val date = remember(entry.modified) { DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(entry.modified)) }
    return "$first  ·  $date"
}

/** The folder's size once measured. Null for files, when switched off, and where Android refuses. */
@Composable
internal fun folderSize(model: com.aveonix.app.AveonixViewModel, entry: FileEntry): String? {
    if (!model.showSizes || !entry.isFolder) return null
    val bytes by androidx.compose.runtime.produceState(model.folderBytes[entry.path], entry.path, model.revision) {
        value = model.folderBytes[entry.path] ?: kotlinx.coroutines.withContext(sizing) {
            com.aveonix.core.FolderSizes.total(java.io.File(entry.path)) { !coroutineContext.isActive }
        }?.also { model.folderBytes[entry.path] = it }
    }
    return bytes?.let { Format.size(it) }
}

// Two walks at a time, so scrolling stays smooth.
@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
private val sizing = kotlinx.coroutines.Dispatchers.IO.limitedParallelism(2)
