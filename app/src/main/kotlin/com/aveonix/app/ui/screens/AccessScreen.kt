package com.aveonix.app.ui.screens

import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.aveonix.app.R

/** First launch, and the explanation shown after access was refused. */
@Composable
fun AccessScreen(denied: Boolean, onGrant: () -> Unit) {
    Message(
        title = stringResource(if (denied) R.string.access_denied_title else R.string.access_title),
        body = stringResource(if (denied) R.string.access_denied_body else R.string.access_body),
        action = stringResource(if (denied) R.string.access_retry else R.string.access_grant),
        onAction = onGrant,
        modifier = Modifier.safeDrawingPadding(),
    )
}
