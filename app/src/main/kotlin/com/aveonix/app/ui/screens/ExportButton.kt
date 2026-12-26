package com.aveonix.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aveonix.app.ui.icons.Glyphs

internal val Glow = Brush.horizontalGradient(listOf(Color(0xFF7C5CFF), Color(0xFF3B82F6), Color(0xFF22D3EE)))

@Composable
internal fun ExportButton(enabled: Boolean, label: String = "Export", tap: () -> Unit) {
    Row(
        Modifier.padding(end = 8.dp).alpha(if (enabled) 1f else 0.4f).clip(CircleShape).background(Glow)
            .clickable(enabled = enabled, onClick = tap)
            .padding(horizontal = 18.dp, vertical = 10.dp),
        Arrangement.spacedBy(8.dp), Alignment.CenterVertically,
    ) {
        Icon(Glyphs.Save, null, Modifier.size(18.dp), tint = Color.White)
        Text(label, maxLines = 1, softWrap = false, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
    }
}
