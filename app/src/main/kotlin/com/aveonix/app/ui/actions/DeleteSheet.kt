package com.aveonix.app.ui.actions

import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.ui.unit.dp
import com.aveonix.app.AveonixViewModel
import com.aveonix.app.R
import com.aveonix.app.ui.theme.Motion
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val HOLD_MILLIS = 900

/** A floating card: it asks, shows what goes and needs a held press. */
@Composable
fun DeleteSheet(model: AveonixViewModel) {
    var paths by remember { mutableStateOf(emptyList<String>()) }
    if (model.confirmingDelete) paths = model.selection.toList()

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
                // Swallows taps so that touching the card does not close it.
                modifier = Modifier.navigationBarsPadding().padding(12.dp).widthIn(max = 640.dp).fillMaxWidth()
                    .pointerInput(Unit) { detectTapGestures { } },
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shadowElevation = 16.dp,
            ) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    DeleteSummary(
                        pluralStringResource(if (model.trashOn) R.plurals.delete_title else R.plurals.delete_forever_title, paths.size, paths.size),
                        paths,
                        stringResource(if (model.trashOn) R.string.delete_body else R.string.delete_forever_body),
                        !model.trashOn,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        FilledTonalButton(model::keepAfterAll, Modifier.weight(1f).height(48.dp)) {
                            Text(stringResource(R.string.action_cancel))
                        }
                        HoldButton(stringResource(R.string.delete_hold), Modifier.weight(1.4f), model::delete)
                    }
                }
            }
        }
    }
}

/** Fills while pressed; letting go early does nothing. A screen reader activates it directly. */
@Composable
fun HoldButton(label: String, modifier: Modifier, onDone: () -> Unit) {
    val done by rememberUpdatedState(onDone)
    val fill = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val colors = MaterialTheme.colorScheme
    Box(
        modifier
            .heightIn(min = 48.dp)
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
        Text(label, style = MaterialTheme.typography.titleMedium, color = if (fill.value > 0.5f) colors.onError else colors.onErrorContainer, maxLines = 1)
    }
}
