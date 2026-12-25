package com.aveonix.app.ui.screens

import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import kotlin.math.abs
import kotlin.math.roundToInt

private const val MASK_SIDE = 720
private const val SOLID = -16777216

private fun maskSize(image: Bitmap): Pair<Int, Int> {
    val s = minOf(1f, MASK_SIDE.toFloat() / maxOf(image.width, image.height))
    return (image.width * s).roundToInt().coerceAtLeast(1) to (image.height * s).roundToInt().coerceAtLeast(1)
}

/** Keeps everything. The starting point for rubbing out by hand. */
internal fun solidMask(image: Bitmap): Bitmap {
    val (w, h) = maskSize(image)
    return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply { eraseColor(SOLID) }
}

private fun apart(a: Int, b: Int) =
    (abs((a shr 16 and 255) - (b shr 16 and 255)) * 3 + abs((a shr 8 and 255) - (b shr 8 and 255)) * 6 + abs((a and 255) - (b and 255))) / 10

/**
 * Floods inwards from the edges of the picture, taking pixels that look like where the flood began
 * and that have no sharp step from their neighbour. Good for plain backgrounds; it is not a model.
 * Everything runs on the phone.
 */
internal fun backgroundMask(image: Bitmap, strength: Float): Bitmap {
    val (w, h) = maskSize(image)
    val pixels = IntArray(w * h)
    Bitmap.createScaledBitmap(image, w, h, true).getPixels(pixels, 0, w, 0, 0, w, h)
    val gone = BooleanArray(w * h)
    val origin = IntArray(w * h)
    val queue = IntArray(w * h)
    var tail = 0
    fun take(at: Int, from: Int) {
        gone[at] = true
        origin[at] = from
        queue[tail++] = at
    }
    for (x in 0 until w) {
        for (at in intArrayOf(x, (h - 1) * w + x)) if (!gone[at]) take(at, pixels[at])
    }
    for (y in 0 until h) {
        for (at in intArrayOf(y * w, y * w + w - 1)) if (!gone[at]) take(at, pixels[at])
    }
    val far = 8 + (strength * 120).toInt()
    val step = 4 + (strength * 36).toInt()
    var head = 0
    while (head < tail) {
        val at = queue[head++]
        val x = at % w
        fun look(next: Int) {
            if (!gone[next] && apart(pixels[next], pixels[at]) <= step && apart(pixels[next], origin[at]) <= far) take(next, origin[at])
        }
        if (x > 0) look(at - 1)
        if (x < w - 1) look(at + 1)
        if (at >= w) look(at - w)
        if (at < w * (h - 1)) look(at + w)
    }
    // Soften the outline so it does not look cut with scissors.
    val alpha = IntArray(w * h) { at ->
        val x = at % w
        val y = at / w
        var kept = 0
        var seen = 0
        for (dy in -1..1) for (dx in -1..1) {
            val nx = x + dx
            val ny = y + dy
            if (nx in 0 until w && ny in 0 until h) {
                seen++
                if (!gone[ny * w + nx]) kept++
            }
        }
        (255 * kept / seen) shl 24
    }
    return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply { setPixels(alpha, 0, w, 0, 0, w, h) }
}

/** A copy of [base] with the person's rubbing applied. */
internal fun brushed(base: Bitmap, strokes: List<CutStroke>): Bitmap {
    if (strokes.isEmpty()) return base
    val mask = base.copy(Bitmap.Config.ARGB_8888, true)
    val canvas = android.graphics.Canvas(mask)
    strokes.forEach { stroke ->
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = SOLID
            strokeWidth = stroke.size * mask.width
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            if (!stroke.restore) xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
        }
        val path = android.graphics.Path()
        stroke.points.forEachIndexed { i, p ->
            if (i == 0) path.moveTo(p.x * mask.width, p.y * mask.height) else path.lineTo(p.x * mask.width, p.y * mask.height)
        }
        if (stroke.points.size == 1) path.lineTo(stroke.points[0].x * mask.width + 0.1f, stroke.points[0].y * mask.height)
        canvas.drawPath(path, paint)
    }
    return mask
}
