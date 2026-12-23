package com.aveonix.app.ui.shell

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aveonix.app.R
import com.aveonix.app.Tab
import com.aveonix.app.ui.icons.Glyphs
import com.aveonix.app.ui.theme.Motion

/** Shrinks the bar while content scrolls up and brings it back on the way down. */
@Stable
class BarScrollState {
    var compact by mutableStateOf(false)
        private set

    fun expand() {
        compact = false
    }

    val connection = object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            if (available.y < -4f) compact = true
            if (available.y > 4f) compact = false
            return Offset.Zero // Only watching; the list keeps the whole scroll.
        }
    }
}

@Composable
fun rememberBarScrollState() = remember { BarScrollState() }

private val ItemWidth = 92.dp
private val ItemWidthCompact = 60.dp

@Composable
fun FloatingBar(
    selected: Tab,
    compact: Boolean,
    onSelect: (Tab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val itemWidth by animateDpAsState(if (compact) ItemWidthCompact else ItemWidth, Motion.smooth(), label = "width")
    // The leading edge moves faster than the trailing one: stretch, then snap.
    val target: Dp = ItemWidth * selected.ordinal
    val fast by animateDpAsState(target, Motion.quick(), label = "lead")
    val slow by animateDpAsState(target, Motion.smooth(), label = "trail")
    val scale = itemWidth / ItemWidth
    val start = minOf(fast, slow) * scale
    val end = maxOf(fast, slow) * scale + itemWidth

    Surface(
        modifier = modifier.navigationBarsPadding().padding(bottom = 16.dp),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shadowElevation = 12.dp,
    ) {
        Box(Modifier.padding(6.dp)) {
            Box(
                Modifier
                    .offset(x = start)
                    .size(width = end - start, height = 52.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.secondaryContainer),
            )
            Row {
                Tab.entries.forEach { tab -> BarItem(tab, tab == selected, compact, itemWidth, onSelect) }
            }
        }
    }
}

@Composable
private fun BarItem(tab: Tab, isSelected: Boolean, compact: Boolean, width: Dp, onSelect: (Tab) -> Unit) {
    val (icon, labelId) = when (tab) {
        Tab.HOME -> Glyphs.Home to R.string.tab_home
        Tab.BROWSE -> Glyphs.Browse to R.string.tab_browse
        Tab.TOOLS -> Glyphs.Tools to R.string.tab_tools
    }
    val label = stringResource(labelId)
    val tint = if (isSelected) {
        MaterialTheme.colorScheme.onSecondaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    Row(
        modifier = Modifier
            .width(width)
            .height(52.dp)
            .clip(CircleShape)
            .selectable(selected = isSelected, role = Role.Tab) { onSelect(tab) }
            .semantics { contentDescription = label },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
        AnimatedVisibility(visible = isSelected && !compact) {
            Row {
                Spacer(Modifier.width(6.dp))
                Text(label, color = tint, style = MaterialTheme.typography.labelLarge, maxLines = 1)
            }
        }
    }
}
