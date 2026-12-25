package com.aveonix.app.ui

import android.content.Context
import androidx.compose.foundation.layout.size
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import com.aveonix.app.ui.icons.Glyphs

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

/** The chosen one is filled and ticked, so it can't be missed on any theme. */
@Composable
fun Pick(chosen: Boolean, label: String, click: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    FilterChip(
        selected = chosen,
        onClick = click,
        label = { Text(label) },
        leadingIcon = if (chosen) {
            { Icon(Glyphs.Check, null, Modifier.size(16.dp)) }
        } else null,
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = colors.primary,
            selectedLabelColor = colors.onPrimary,
            selectedLeadingIconColor = colors.onPrimary,
        ),
    )
}
