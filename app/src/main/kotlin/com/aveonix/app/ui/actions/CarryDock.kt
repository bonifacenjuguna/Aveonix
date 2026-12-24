package com.aveonix.app.ui.actions

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.aveonix.app.Carry
import com.aveonix.app.R
import com.aveonix.app.ui.theme.Motion
import kotlinx.coroutines.launch

/**
 * The files you picked up, as a small stack. Drag it onto a folder, or walk to
 * one and press Drop. [onDrag] reports the finger in root coordinates.
 */
@Composable
fun CarryDock(
    carry: Carry,
    onDrag: (Offset) -> Unit,
    onRelease: () -> Unit,
    onPlaced: (Rect) -> Unit,
    onNewFolder: () -> Unit,
    onCancel: () -> Unit,
    onDrop: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(32.dp)
    // Not a Surface: that would clip the stack as it is dragged out.
    CompositionLocalProvider(LocalContentColor provides colors.onSurface) {
        Column(
            modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 16.dp)
                .onGloballyPositioned { onPlaced(it.boundsInRoot()) }
                .shadow(12.dp, shape, clip = false)
                .background(colors.surfaceContainerHigh, shape)
                .padding(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Stack(carry.paths.size, onDrag, onRelease)
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    val title = if (carry.move) R.plurals.carry_move else R.plurals.carry_copy
                    Text(
                        pluralStringResource(title, carry.paths.size, carry.paths.size),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        stringResource(R.string.carry_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onCancel) { Text(stringResource(R.string.action_cancel)) }
                TextButton(onClick = onNewFolder) { Text(stringResource(R.string.new_folder)) }
                Button(onClick = onDrop) { Text(stringResource(R.string.action_drop)) }
            }
        }
    }
}

@Composable
private fun Stack(count: Int, onDrag: (Offset) -> Unit, onRelease: () -> Unit) {
    val drag by rememberUpdatedState(onDrag)
    val release by rememberUpdatedState(onRelease)
    val scope = rememberCoroutineScope()
    var offset by remember { mutableStateOf(Offset.Zero) }
    var home by remember { mutableStateOf<LayoutCoordinates?>(null) }

    fun letGo() {
        release()
        scope.launch {
            Animatable(offset, Offset.VectorConverter).animateTo(Offset.Zero, Motion.playful()) { offset = value }
        }
    }

    Box(
        Modifier
            .size(72.dp)
            .onGloballyPositioned { home = it }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDrag = { change, amount ->
                        change.consume()
                        offset += amount
                        home?.let { drag(it.localToRoot(change.position)) }
                    },
                    onDragEnd = { letGo() },
                    onDragCancel = { letGo() },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.graphicsLayer {
                translationX = offset.x
                translationY = offset.y
            },
            contentAlignment = Alignment.Center,
        ) {
            val colors = MaterialTheme.colorScheme
            for (index in minOf(count, 3) - 1 downTo 0) {
                Box(
                    Modifier
                        .size(width = 46.dp, height = 58.dp)
                        .graphicsLayer {
                            rotationZ = index * 11f
                            alpha = 1f - index * 0.25f
                        }
                        .background(colors.primary, RoundedCornerShape(12.dp)),
                )
            }
            Text("$count", style = MaterialTheme.typography.titleLarge, color = colors.onPrimary)
        }
    }
}
