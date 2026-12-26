@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.aveonix.app.ui.screens

import androidx.compose.foundation.layout.width
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import kotlin.math.abs
import androidx.compose.ui.zIndex
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.onClick
import androidx.compose.foundation.shape.*
import androidx.compose.ui.draw.*
import com.aveonix.app.ui.shell.Dock
import com.aveonix.app.ui.shell.DockItem
import com.aveonix.app.Tab
import androidx.compose.ui.graphics.graphicsLayer
import android.text.format.Formatter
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
import com.aveonix.app.AveonixViewModel
import com.aveonix.app.Category
import com.aveonix.app.R
import com.aveonix.app.ui.icons.Glyphs
import com.aveonix.core.FileKind

@Composable
fun HomeScreen(model: AveonixViewModel, onMenu: () -> Unit) {
    LaunchedEffect(model.volumes, model.revision) { model.countCategories() }
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(onClick = onMenu, shape = CircleShape, color = colors.surfaceContainerLow) {
                Icon(Glyphs.Menu, stringResource(R.string.open_menu), Modifier.padding(10.dp), tint = colors.primary)
            }
            Spacer(Modifier.weight(1f))
            Text("Aveonix", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.weight(1f))
            Spacer(Modifier.width(44.dp))
        }
        if (model.hasAccess == false) AccessBeacon(com.aveonix.app.ui.rememberAccessRequest(model), Modifier.height(232.dp))
        else {
            Text(stringResource(R.string.recent), Modifier.padding(horizontal = 20.dp), style = MaterialTheme.typography.labelLarge, color = colors.onSurfaceVariant)
            RecentStack(model, Modifier.height(212.dp).fillMaxWidth())
        }
        Preview(model)
        Surface(onClick = model::openSearch, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), shape = CircleShape, color = colors.surfaceContainerLow) {
            Row(Modifier.height(54.dp).padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Glyphs.Search, null, tint = colors.primary)
                Text(stringResource(R.string.search_files), Modifier.padding(start = 12.dp), color = colors.onSurfaceVariant)
            }
        }
        Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), Arrangement.spacedBy(8.dp)) {
            val first = listOf(FileKind.IMAGE, FileKind.AUDIO, FileKind.DOCUMENT, FileKind.VIDEO).map { kind ->
                Category.entries.first { it.kind == kind && it != Category.DOWNLOADS }
            }
            (first + (Category.entries - first.toSet())).chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    pair.forEach { c ->
                        Row(
                            Modifier.weight(1f).height(if (model.volumes.any { it.removable }) 58.dp else 72.dp).clip(RoundedCornerShape(20.dp))
                                .background(colors.surfaceContainerLow)
                                .tapOnly { model.openCategory(c) }
                                .padding(start = 18.dp, end = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(if (c == Category.DOWNLOADS) Glyphs.Download else Glyphs.of(c.kind), null, tint = colors.primary)
                            Column(Modifier.padding(start = 18.dp)) {
                                Text(stringResource(c.title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                val bytes = if (c == Category.APPS) model.appBytes else model.sizes[c].takeIf { model.hasAccess == true }
                                Text(bytes?.let { Formatter.formatFileSize(context, it) } ?: "", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium, color = colors.onSurfaceVariant, maxLines = 1)
                            }
                        }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
            DeviceCards(model)
        }
        Spacer(Modifier.weight(1f))
        Dock(wrap = true, modifier = Modifier.align(Alignment.CenterHorizontally), items = listOf(
            DockItem(Glyphs.Browse, R.string.tab_browse) { model.select(Tab.BROWSE) },
            DockItem(Glyphs.Star, R.string.starred, click = model::openFavorites),
            DockItem(Glyphs.Lock, R.string.vault) { if (!model.needsAccess()) model.vaultPage = com.aveonix.app.VaultPage.OPEN },
            DockItem(Glyphs.Tools, R.string.tab_tools) { model.select(Tab.TOOLS) },
        ))
    }
}

/** A coverflow: the centre stands tall while its neighbours turn away behind it. */
@Composable
private fun RecentStack(model: AveonixViewModel, modifier: Modifier) {
    val media = model.latest.entries.filter { it.key.kind == FileKind.IMAGE || it.key.kind == FileKind.VIDEO }
        .flatMap { it.value }.distinctBy { it.path }.sortedByDescending { it.modified }.take(14)
    val state = rememberPagerState { media.size }
    HorizontalPager(
        state, modifier, contentPadding = PaddingValues(horizontal = 84.dp),
        pageSpacing = (-18).dp, beyondViewportPageCount = 2, key = { media[it].path },
    ) { page ->
        val entry = media[page]
        Box(
            Modifier.zIndex(-abs(page - state.currentPage).toFloat()).fillMaxSize().padding(vertical = 6.dp)
                .graphicsLayer {
                    val away = ((state.currentPage - page) + state.currentPageOffsetFraction).coerceIn(-1.5f, 1.5f)
                    val scale = 1f - 0.22f * abs(away)
                    scaleX = scale
                    scaleY = scale
                    rotationY = 38f * away
                    alpha = 1f - 0.3f * abs(away)
                    cameraDistance = 9f * density
                }
                .clip(RoundedCornerShape(24.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .tapOnly {
                    val same = media.filter { it.kind == entry.kind }
                    model.preview = same to same.indexOf(entry)
                },
        ) { Thumb(entry, Modifier.fillMaxSize(), 640) }
    }
}

/** Opens only on a quick, still tap: holding or dragging does nothing. */
@Composable
private fun Modifier.tapOnly(action: () -> Unit): Modifier {
    val click by rememberUpdatedState(action)
    return semantics { onClick { click(); true } }.pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            while (true) {
                val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                if (change.isConsumed ||
                    (change.position - down.position).getDistance() > viewConfiguration.touchSlop ||
                    change.uptimeMillis - down.uptimeMillis >= viewConfiguration.longPressTimeoutMillis
                ) break
                if (!change.pressed) {
                    click()
                    break
                }
            }
        }
    }
}
