package com.aveonix.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import android.content.Context
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.edit

/** A number that is still there after leaving the screen or closing the app. */
@Composable
fun rememberChoice(key: String, default: Int): MutableState<Int> {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("choices", Context.MODE_PRIVATE) }
    val state = remember(key) { mutableStateOf(prefs.getInt(key, default)) }
    return remember(key) {
        object : MutableState<Int> {
            override var value: Int
                get() = state.value
                set(new) {
                    state.value = new
                    prefs.edit { putInt(key, new) }
                }
            override fun component1() = value
            override fun component2(): (Int) -> Unit = { value = it }
        }
    }
}

/** A pill. The chosen one is filled, and the words never wrap. */
@Composable
fun Pick(chosen: Boolean, label: String, icon: ImageVector? = null, click: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val ink = if (chosen) colors.onPrimary else colors.onSurface
    Row(
        Modifier.padding(vertical = 3.dp).clip(CircleShape)
            .background(if (chosen) colors.primary else colors.onSurface.copy(alpha = 0.08f))
            .selectable(chosen, role = Role.Tab, onClick = click)
            .heightIn(min = 36.dp).padding(horizontal = 14.dp),
        Arrangement.Center, Alignment.CenterVertically,
    ) {
        if (icon != null) Icon(icon, null, Modifier.padding(end = 6.dp).size(16.dp), tint = ink)
        Text(label, color = ink, maxLines = 1, softWrap = false, style = MaterialTheme.typography.labelLarge)
    }
}
