package com.aveonix.app.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.media.MediaMetadataRetriever
import kotlin.math.PI
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

// Everything laid over the video is drawn here, so that the preview and the saved file match.

internal fun frameOf(path: String, ms: Long): Bitmap? {
    val reader = MediaMetadataRetriever()
    return try {
        reader.setDataSource(path)
        reader.getFrameAtTime(ms.coerceAtLeast(0) * 1000, MediaMetadataRetriever.OPTION_CLOSEST)
    } catch (e: Exception) {
        null
    } finally {
        reader.release()
    }
}

/** The last picture of a clip as the viewer saw it, which a transition then carries away. */
internal fun lastPicture(clip: Clip, width: Int, height: Int, fill: Boolean): Bitmap? {
    val frame = frameOf(clip.path, clip.to - 60) ?: return null
    val out = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(out)
    canvas.drawColor(android.graphics.Color.BLACK)
    val sideways = clip.turns % 2 == 1
    val w = (if (sideways) frame.height else frame.width).toFloat()
    val h = (if (sideways) frame.width else frame.height).toFloat()
    val fit = if (fill) maxOf(width / w, height / h) else minOf(width / w, height / h)
    val end = clip.at(clip.to)
    canvas.translate(width / 2f + end.panX * width, height / 2f + end.panY * height)
    canvas.scale(end.zoom * fit, end.zoom * fit)
    canvas.rotate(clip.turns * 90f)
    if (clip.mirrored) canvas.scale(-1f, 1f)
    val paint = Paint(Paint.FILTER_BITMAP_FLAG)
    if (clip.coloured) paint.colorFilter = android.graphics.ColorMatrixColorFilter(clip.colours())
    canvas.drawBitmap(frame, -frame.width / 2f, -frame.height / 2f, paint)
    return out
}

/** Draws the outgoing picture part way ([p] from 0 to 1) through a moving transition. */
internal fun drawLeaving(canvas: Canvas, old: Bitmap, cross: Cross, p: Float, width: Float, height: Float) {
    val paint = Paint(Paint.FILTER_BITMAP_FLAG)
    val whole = RectF(0f, 0f, width, height)
    val ease = p * p * (3 - 2 * p)
    canvas.save()
    when (cross) {
        Cross.DISSOLVE -> paint.alpha = ((1 - ease) * 255).roundToInt()
        Cross.SLIDE -> canvas.translate(-ease * width, 0f)
        Cross.UP -> canvas.translate(0f, -ease * height)
        Cross.WIPE -> canvas.clipRect(ease * width, 0f, width, height)
        Cross.CIRCLE -> canvas.clipOutPath(Path().apply { addCircle(width / 2, height / 2, ease * hypot(width, height) / 2 + 0.1f, Path.Direction.CW) })
        Cross.ZOOM -> {
            canvas.scale(1 + ease, 1 + ease, width / 2, height / 2)
            paint.alpha = ((1 - ease) * 255).roundToInt()
        }
        Cross.SPIN -> {
            canvas.rotate(ease * 180, width / 2, height / 2)
            canvas.scale(1 - ease, 1 - ease, width / 2, height / 2)
        }
        else -> Unit
    }
    canvas.drawBitmap(old, null, whole, paint)
    canvas.restore()
}

private val noise: Bitmap by lazy {
    val random = java.util.Random(7)
    val pixels = IntArray(128 * 128) { if (random.nextBoolean()) (random.nextInt(34) shl 24) or 0xFFFFFF else random.nextInt(34) shl 24 }
    Bitmap.createBitmap(pixels, 128, 128, Bitmap.Config.ARGB_8888)
}

private fun paintTitle(canvas: Canvas, width: Float, height: Float, raw: Title, time: Long, image: Bitmap?) {
    val t = raw.at(time)
    val age = (time - t.start).coerceAtLeast(0)
    val left = (t.end - time).coerceAtLeast(0)
    val inward = (age / 450f).coerceAtMost(1f)
    var alpha = t.alpha
    var grow = 1f
    var lift = 0f
    var text = t.text
    when (t.anim) {
        Anim.FADE -> alpha *= minOf(inward, (left / 450f).coerceAtMost(1f))
        // Grows a little past its size, then settles.
        Anim.POP -> grow = (inward + sin(inward * PI).toFloat() * 0.25f).coerceAtLeast(0.01f)
        Anim.RISE -> {
            lift = (1 - inward) * (1 - inward) * height * 0.15f
            alpha *= inward
        }
        Anim.TYPE -> {
            var count = (age / 70).toInt().coerceIn(0, text.length)
            // Never cuts an emoji in half.
            if (count in 1 until text.length && Character.isHighSurrogate(text[count - 1])) count++
            text = text.take(count)
        }
        Anim.PULSE -> grow = 1f + sin(age / 1000.0 * PI * 2).toFloat() * 0.07f
        Anim.NONE -> Unit
    }
    val opacity = (alpha * 255).roundToInt().coerceIn(0, 255)
    canvas.save()
    canvas.translate(t.x * width, t.y * height + lift)
    canvas.rotate(t.angle)
    canvas.scale(grow, grow)
    if (t.image != null) {
        if (image != null) {
            val w = t.size * width * 2
            val h = w * image.height / image.width
            val box = RectF(-w / 2, -h / 2, w / 2, h / 2)
            val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG).apply { this.alpha = opacity }
            if (t.from < 0) canvas.drawBitmap(image, null, box, paint) else {
                // A video layer gets rounded corners, a soft shadow and a fine white edge.
                val round = w * 0.05f
                canvas.drawRoundRect(RectF(box).apply { offset(0f, w * 0.025f) }, round, round, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.BLACK; this.alpha = opacity / 3 })
                canvas.save()
                canvas.clipPath(android.graphics.Path().apply { addRoundRect(box, round, round, android.graphics.Path.Direction.CW) })
                canvas.drawBitmap(image, null, box, paint)
                canvas.restore()
                canvas.drawRoundRect(box, round, round, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = w * 0.012f; color = android.graphics.Color.WHITE; this.alpha = opacity })
            }
        }
        canvas.restore()
        return
    }
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = (t.size * width).coerceAtLeast(1f)
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(t.font.family, Typeface.BOLD)
        color = t.colour
        this.alpha = opacity
    }
    val lines = t.text.split('\n')
    val high = paint.fontSpacing
    val dark = if (t.colour == -16777216) -1 else -16777216
    if (!t.sticker && t.style == TextStyle.LABEL) {
        val wide = lines.maxOf { paint.measureText(it) } / 2 + paint.textSize * 0.35f
        val back = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = dark; this.alpha = opacity * 4 / 5 }
        canvas.drawRoundRect(RectF(-wide, -high * lines.size / 2, wide, high * lines.size / 2), high / 4, high / 4, back)
    }
    if (!t.sticker) when (t.style) {
        TextStyle.SHADOW -> paint.setShadowLayer(paint.textSize / 10, 0f, paint.textSize / 20, 0x99000000.toInt())
        TextStyle.NEON -> paint.setShadowLayer(paint.textSize / 3, 0f, 0f, t.colour)
        else -> Unit
    }
    text.split('\n').forEachIndexed { i, line ->
        val y = (i - (lines.size - 1) / 2f) * high - (paint.ascent() + paint.descent()) / 2
        if (!t.sticker && t.style == TextStyle.OUTLINE) {
            val edge = Paint(paint).apply { style = Paint.Style.STROKE; strokeWidth = textSize / 8; color = dark; this.alpha = opacity }
            canvas.drawText(line, 0f, y, edge)
        }
        canvas.drawText(line, 0f, y, paint)
    }
    canvas.restore()
}

/** The transition into the clip at [time], if one is running. */
private fun crossAt(project: Project, time: Long): Pair<Clip, Float>? {
    var start = 0L
    project.clips.forEachIndexed { i, clip ->
        if (i > 0 && clip.cross != Cross.NONE) {
            val wide = minOf(clip.crossMs.toLong(), clip.duration, project.clips[i - 1].duration).coerceAtLeast(1)
            if (clip.cross == Cross.BLACK || clip.cross == Cross.WHITE) {
                // Dips meet in the middle of the cut.
                val near = kotlin.math.abs(time - start)
                if (near < wide / 2) return clip to 1f - near / (wide / 2f)
            } else if (time >= start && time < start + wide) return clip to (time - start) / wide.toFloat()
        }
        start += clip.duration
    }
    return null
}

/** True when the overlay changes on every frame at [time]. */
internal fun alive(project: Project, time: Long) = project.grain || project.leak || project.meter || crossAt(project, time) != null ||
    project.titles.any { (it.anim != Anim.NONE || it.keys.isNotEmpty()) && time >= it.start && time < it.end }

/** [old] holds each incoming clip's outgoing picture, by clip id. */
internal fun paintOver(
    canvas: Canvas, width: Float, height: Float, project: Project, time: Long,
    old: Map<Long, Bitmap>, images: Map<String, Bitmap>,
) {
    crossAt(project, time)?.let { (clip, p) ->
        if (clip.cross == Cross.BLACK || clip.cross == Cross.WHITE) {
            val tone = if (clip.cross == Cross.BLACK) 0 else 255
            canvas.drawColor(android.graphics.Color.argb((p * 255).roundToInt().coerceIn(0, 255), tone, tone, tone))
        } else old[clip.id]?.let { drawLeaving(canvas, it, clip.cross, p, width, height) }
    }
    if (project.vignette > 0f) {
        val paint = Paint().apply {
            shader = RadialGradient(
                width / 2, height / 2, hypot(width, height) / 2,
                intArrayOf(0, 0, android.graphics.Color.argb((project.vignette * 230).roundToInt(), 0, 0, 0)),
                floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, width, height, paint)
    }
    if (project.leak) {
        val x = width * (0.5f + 0.6f * sin(time / 1400.0).toFloat())
        val paint = Paint().apply { shader = RadialGradient(x, 0f, maxOf(width, height) * 0.7f, 0x66FF8A3D, 0, Shader.TileMode.CLAMP) }
        canvas.drawRect(0f, 0f, width, height, paint)
    }
    if (project.grain) {
        val shift = ((time / 40) * 37 % 128).toFloat()
        val grain = BitmapShader(noise, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
        grain.setLocalMatrix(Matrix().apply { setTranslate(shift, shift * 3 % 128) })
        canvas.drawRect(0f, 0f, width, height, Paint().apply { shader = grain })
    }
    if (project.bars) {
        val bar = height * 0.11f
        val black = Paint().apply { color = android.graphics.Color.BLACK }
        canvas.drawRect(0f, 0f, width, bar, black)
        canvas.drawRect(0f, height - bar, width, height, black)
    }
    project.titles.filter { time >= it.start && time < it.end }.forEach { paintTitle(canvas, width, height, it, time, it.image?.let { path -> (if (it.from >= 0) LayerFrames.get(path, it.from + time - it.start, it.id) else null) ?: images[path] }) }
    if (project.meter && project.duration > 0) {
        val thick = maxOf(2f, height * 0.008f)
        val end = width * time / project.duration
        val paint = Paint().apply { shader = LinearGradient(0f, 0f, width, 0f, 0xFF7C5CFF.toInt(), 0xFF22D3EE.toInt(), Shader.TileMode.CLAMP) }
        canvas.drawRect(Rect(0, (height - thick).toInt(), end.toInt(), height.toInt()), paint)
    }
}
