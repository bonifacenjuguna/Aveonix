package com.aveonix.app.ui

import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp

/** At least [phone] columns; wider screens get more of them instead of longer or giant cells. */
data class Fit(private val phone: Int, private val cell: Dp) : GridCells {
    override fun Density.calculateCrossAxisCellSizes(availableSize: Int, spacing: Int): List<Int> {
        val count = maxOf(phone, (availableSize + spacing) / (cell.roundToPx() + spacing))
        val room = availableSize - spacing * (count - 1)
        return List(count) { room / count + if (it < room % count) 1 else 0 }
    }
}

/** A square taking [part] of the width, but never taller than the room it has. */
fun Modifier.squareFit(part: Float) = layout { measurable, limits ->
    val side = minOf((limits.maxWidth * part).toInt(), limits.maxHeight)
    val placed = measurable.measure(Constraints.fixed(side, side))
    layout(side, side) { placed.place(0, 0) }
}
