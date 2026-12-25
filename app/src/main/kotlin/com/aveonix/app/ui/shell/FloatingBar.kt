@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.aveonix.app.ui.shell

import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.*
import androidx.compose.runtime.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

class DockItem(val icon: ImageVector, val label: Int, val on: Boolean = false, val click: () -> Unit)

/** Icons only; the chosen one opens out to show its name. */
@Composable
fun Dock(items: List<DockItem>, modifier: Modifier = Modifier, named: Boolean = true, wrap: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    Surface(modifier = modifier.then(if (wrap) Modifier else Modifier.fillMaxWidth()).padding(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 14.dp), shape = RoundedCornerShape(30.dp), color = colors.surfaceContainerLow, shadowElevation = 0.dp) {
        if (named) Row(Modifier.padding(horizontal = 6.dp, vertical = 6.dp)) {
            // Every control says what it does; the active one gets a capsule.
            items.forEach {
                Column((if (wrap) Modifier.width(72.dp) else Modifier.weight(1f)).clip(RoundedCornerShape(20.dp)).clickable(onClick = it.click), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(52.dp, 30.dp).clip(CircleShape).background(if (it.on) colors.primaryContainer else Color.Transparent), Alignment.Center) {
                        Icon(it.icon, null, Modifier.size(24.dp), tint = colors.primary)
                    }
                    Text(stringResource(it.label), style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        } else Row(Modifier.padding(4.dp), Arrangement.SpaceBetween) {
            val choosing = items.any { it.on }
            items.forEach {
                Row(
                    (if (it.on && choosing) Modifier.weight(1f) else Modifier).height(54.dp).clip(CircleShape)
                        .background(if (it.on) colors.primaryContainer else Color.Transparent)
                        .clickable(onClick = it.click).animateContentSize().padding(horizontal = 11.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(it.icon, stringResource(it.label), Modifier.size(26.dp), tint = colors.primary)
                    if (it.on) Text(stringResource(it.label), Modifier.padding(start = 6.dp), maxLines = 1, softWrap = false, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}
