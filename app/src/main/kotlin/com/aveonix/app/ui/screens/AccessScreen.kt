package com.aveonix.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.aveonix.app.R
import com.aveonix.app.ui.icons.Glyphs

/** A still lock in the theme's own ink: white on dark, black on light. */
@Composable
private fun Lock(size: Int) {
    val colors = MaterialTheme.colorScheme
    Box(Modifier.size(size.dp).background(colors.onBackground, CircleShape), Alignment.Center) {
        Icon(Glyphs.Lock, null, Modifier.size((size * 0.44f).dp), tint = colors.background)
    }
}

@Composable
private fun Allow(label: String, tap: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Text(
        label, Modifier.clip(CircleShape).background(colors.onBackground).clickable(onClick = tap).padding(horizontal = 26.dp, vertical = 11.dp),
        color = colors.background, fontWeight = FontWeight.Bold,
    )
}

/** Sits at the top of Home until access is given. */
@Composable
internal fun AccessBeacon(onGrant: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), Arrangement.Center, Alignment.CenterHorizontally) {
        Lock(72)
        Text("Your files are waiting", Modifier.padding(top = 16.dp, bottom = 12.dp), style = MaterialTheme.typography.titleMedium)
        Allow(stringResource(R.string.access_grant), onGrant)
    }
}

/** First launch, and again when something that needs files is tapped. */
@Composable
fun AccessScreen(denied: Boolean, onGrant: () -> Unit, onLater: () -> Unit) {
    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            .pointerInput(Unit) { detectTapGestures { } }.safeDrawingPadding().padding(32.dp),
        Arrangement.Center, Alignment.CenterHorizontally,
    ) {
        Lock(96)
        Text(
            stringResource(if (denied) R.string.access_denied_title else R.string.access_title),
            Modifier.padding(top = 24.dp), style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center,
        )
        Text(
            stringResource(if (denied) R.string.access_denied_body else R.string.access_body),
            Modifier.padding(top = 10.dp, bottom = 24.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
        )
        Allow(stringResource(if (denied) R.string.access_retry else R.string.access_grant), onGrant)
        com.aveonix.app.ui.IconAct(onLater, Modifier.padding(top = 6.dp), label = "Not now")
    }
}
