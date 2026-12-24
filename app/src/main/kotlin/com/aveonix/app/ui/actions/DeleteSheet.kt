package com.aveonix.app.ui.actions

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aveonix.app.AveonixViewModel
import com.aveonix.app.R
import com.aveonix.app.ui.theme.Motion
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

private const val HOLD_MILLIS = 900

/** Delete is permanent until 0.3, so it asks, shows what goes and needs a held press. */
@Composable
fun DeleteSheet(model: AveonixViewModel) {
    var names by remember { mutableStateOf(emptyList<String>()) }
    if (model.confirmingDelete) names = model.selection.map { File(it).name }

    AnimatedVisibility(model.confirmingDelete, enter = fadeIn(Motion.quick()), exit = fadeOut(Motion.quick())) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.6f))
                .pointerInput(Unit) { detectTapGestures { model.keepAfterAll() } },
        )
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        AnimatedVisibility(
            model.confirmingDelete,
            enter = slideInVertically(Motion.smooth()) { it },
            exit = slideOutVertically(Motion.smooth()) { it },
        ) {
            Surface(
                // Swallows taps so that touching the sheet does not close it.
                modifier = Modifier.fillMaxWidth().pointerInput(Unit) { detectTapGestures { } },
                shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
            ) {
                Column(
                    Modifier.navigationBarsPadding().padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        pluralStringResource(R.plurals.delete_title, names.size, names.size),
                        style = MaterialTheme.typography.headlineSmall,
                    )
                    names.take(3).forEach { Text(it, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    if (names.size > 3) Text(stringResource(R.string.and_more, names.size - 3))
                    Text(
                        stringResource(R.string.delete_body),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    HoldButton(stringResource(R.string.delete_hold), onDone = model::delete)
                    TextButton(onClick = model::keepAfterAll, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.action_cancel))
                    }
                }
            }
        }
    }
}

/** Fills while pressed; letting go early does nothing. A screen reader activates it directly. */
@Composable
private fun HoldButton(label: String, onDone: () -> Unit) {
    val done by rememberUpdatedState(onDone)
    val fill = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val colors = MaterialTheme.colorScheme
    Box(
        Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .heightIn(min = 60.dp)
            .clip(CircleShape)
            .background(colors.errorContainer)
            .drawBehind { drawRect(colors.error, size = Size(size.width * fill.value, size.height)) }
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        // Timed with delay, so turning animations off cannot make it instant.
                        val timer = scope.launch {
                            delay(HOLD_MILLIS.toLong())
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            done()
                        }
                        val filling = scope.launch { fill.animateTo(1f, tween(HOLD_MILLIS, easing = LinearEasing)) }
                        tryAwaitRelease()
                        timer.cancel()
                        filling.cancel()
                        scope.launch { fill.animateTo(0f, Motion.quick()) }
                    },
                )
            }
            .semantics(mergeDescendants = true) {
                role = Role.Button
                onClick(label) {
                    done()
                    true
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = MaterialTheme.typography.titleMedium, color = colors.onErrorContainer)
    }
}
