package com.aveonix.app.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

internal val WholePicture = Rect(0f, 0f, 1f, 1f)
private const val BLACK = -16777216
private const val WHITE = -1

internal enum class Param(val label: String, val low: Float, val high: Float) {
    EXPOSURE("Exposure", -1f, 1f), BRIGHTNESS("Brightness", -0.4f, 0.4f), CONTRAST("Contrast", -0.5f, 0.5f),
    SATURATION("Saturation", -1f, 1f), WARMTH("Warmth", -0.3f, 0.3f), TINT("Tint", -0.3f, 0.3f),
    HUE("Hue", -1f, 1f), FADE("Fade", 0f, 0.4f), VIGNETTE("Vignette", 0f, 1f), GRAIN("Grain", 0f, 1f),
}

internal enum class Look(val label: String, val sat: Float, val r: Float, val g: Float, val b: Float, val lift: Float = 0f) {
    NONE("Original", 1f, 1f, 1f, 1f), VIVID("Vivid", 1.45f, 1.05f, 1.05f, 1.05f, -8f), PUNCH("Punch", 1.3f, 1.18f, 1.18f, 1.18f, -24f),
    WARM("Warm", 1.05f, 1.12f, 1.02f, 0.86f), COOL("Cool", 1f, 0.88f, 1f, 1.14f), GOLDEN("Golden", 1.15f, 1.18f, 1.06f, 0.8f),
    SUNSET("Sunset", 1.2f, 1.22f, 0.94f, 0.82f, 6f), ROSE("Rose", 1f, 1.14f, 0.96f, 1.04f, 4f), TEAL("Teal", 1.1f, 0.86f, 1.06f, 1.08f),
    FOREST("Forest", 0.9f, 0.92f, 1.08f, 0.9f), DREAM("Dream", 0.92f, 0.96f, 0.94f, 1.02f, 26f), FILM("Film", 0.82f, 1.02f, 0.98f, 0.9f, 18f),
    FADED("Faded", 0.8f, 0.82f, 0.82f, 0.82f, 36f), MONO("Mono", 0f, 1f, 1f, 1f), SILVER("Silver", 0f, 0.95f, 0.97f, 1.02f, 20f),
    NOIR("Noir", 0f, 1.35f, 1.35f, 1.35f, -42f), SEPIA("Sepia", 0f, 1.15f, 0.98f, 0.76f, 6f), NIGHT("Night", 0.7f, 0.72f, 0.8f, 1.02f),
}

internal enum class Pen(val label: String) {
    BRUSH("Brush"), MARKER("Highlighter"), NEON("Neon"), DASH("Dashed"), ARROW("Arrow"), LINE("Line"),
    BOX("Box"), OVAL("Oval"), FILL("Solid box"), BLUR("Pixelate"), ERASER("Eraser"),
}

internal enum class TextStyle(val label: String) { SHADOW("Shadow"), PLAIN("Plain"), OUTLINE("Outline"), LABEL("Label"), NEON("Neon") }

internal enum class TextFont(val label: String, val family: String) {
    SANS("Sans", "sans-serif"), SERIF("Serif", "serif"), SCRIPT("Script", "cursive"),
    NARROW("Narrow", "sans-serif-condensed"), CODE("Code", "monospace"),
}

internal enum class FrameStyle(val label: String) {
    NONE("None"), SOLID("Border"), ROUNDED("Rounded"), POLAROID("Polaroid"), DOUBLE("Gallery"),
    LINE("Inset"), FILM("Film"), BLUR("Blur square"),
}

/** Points and sizes are fractions of the upright picture, so preview and saved file match. */
internal data class DrawMark(val pen: Pen, val points: List<Offset>, val colour: Int, val size: Float, val alpha: Float = 1f)

/** A text or sticker that can be moved, pinched and turned. [size] is a fraction of picture width. */
internal data class Item(
    val id: Long, val text: String, val centre: Offset, val size: Float, val colour: Int = WHITE,
    val angle: Float = 0f, val style: TextStyle = TextStyle.SHADOW, val font: TextFont = TextFont.SANS,
    val alpha: Float = 1f, val sticker: Boolean = false,
    /** Set for arrows and shapes: [size] is then the length, [tall] the height and [line] the thickness. */
    val shape: Pen? = null, val tall: Float = 0f, val line: Float = 0f,
)

internal val Pen.isShape get() = this == Pen.ARROW || this == Pen.LINE || this == Pen.BOX || this == Pen.OVAL || this == Pen.FILL
internal val Pen.isStraight get() = this == Pen.ARROW || this == Pen.LINE

/** A finger stroke that rubs out, or brings back, part of the picture. */
internal data class CutStroke(val restore: Boolean, val points: List<Offset>, val size: Float)

/** A removed background. [back] is the new background colour, or null for see-through. */
internal data class Cutout(
    val auto: Boolean = true, val strength: Float = 0.35f, val strokes: List<CutStroke> = emptyList(), val back: Int? = null,
)

internal data class PhotoEdit(
    val turns: Int = 0, val mirrored: Boolean = false, val straighten: Float = 0f, val crop: Rect = WholePicture,
    val values: Map<Param, Float> = emptyMap(), val look: Look = Look.NONE, val strength: Float = 1f,
    val marks: List<DrawMark> = emptyList(), val items: List<Item> = emptyList(),
    val frame: FrameStyle = FrameStyle.NONE, val frameSize: Float = 0.05f, val frameColour: Int = WHITE,
    val caption: String = "", val scale: Int = 100, val cut: Cutout? = null,
)

internal fun PhotoEdit.value(p: Param) = values[p] ?: 0f

internal fun tones(edit: PhotoEdit, look: Look = edit.look): FloatArray {
    fun gains(r: Float, g: Float, b: Float, lift: Float) =
        ColorMatrix(floatArrayOf(r, 0f, 0f, 0f, lift, 0f, g, 0f, 0f, lift, 0f, 0f, b, 0f, lift, 0f, 0f, 0f, 1f, 0f))
    val result = ColorMatrix().apply { setSaturation(1f + edit.value(Param.SATURATION)) }
    val hue = edit.value(Param.HUE) * Math.PI
    if (hue != 0.0) {
        val c = cos(hue).toFloat()
        val s = sin(hue).toFloat()
        val r = 0.213f
        val g = 0.715f
        val b = 0.072f
        result.postConcat(
            ColorMatrix(
                floatArrayOf(
                    r + c * (1 - r) - s * r, g - c * g - s * g, b - c * b + s * (1 - b), 0f, 0f,
                    r - c * r + s * 0.143f, g + c * (1 - g) + s * 0.140f, b - c * b - s * 0.283f, 0f, 0f,
                    r - c * r - s * (1 - r), g - c * g + s * g, b + c * (1 - b) + s * b, 0f, 0f,
                    0f, 0f, 0f, 1f, 0f,
                ),
            ),
        )
    }
    val k = edit.strength
    fun mix(v: Float) = 1f + (v - 1f) * k
    result.postConcat(ColorMatrix().apply { setSaturation(mix(look.sat)) })
    result.postConcat(gains(mix(look.r), mix(look.g), mix(look.b), look.lift * k))
    val warm = edit.value(Param.WARMTH)
    val tint = edit.value(Param.TINT)
    result.postConcat(gains(1f + warm, 1f - tint, 1f - warm, 0f))
    val exposure = Math.pow(2.0, edit.value(Param.EXPOSURE).toDouble()).toFloat()
    result.postConcat(gains(exposure, exposure, exposure, 0f))
    val fade = edit.value(Param.FADE)
    val c = (1f + edit.value(Param.CONTRAST)) * (1f - fade)
    val lift = 128f * (1f - c) * (1f - fade) + edit.value(Param.BRIGHTNESS) * 255f + fade * 90f
    result.postConcat(gains(c, c, c, lift))
    return result.array
}

/** Reads the light range of the picture and proposes gentle corrections. */
internal fun autoValues(image: Bitmap): Map<Param, Float> {
    val levels = IntArray(256)
    var count = 0
    for (y in 0 until image.height step (image.height / 96).coerceAtLeast(1)) {
        for (x in 0 until image.width step (image.width / 96).coerceAtLeast(1)) {
            val p = image.getPixel(x, y)
            val light = ((p shr 16 and 255) * 54 + (p shr 8 and 255) * 183 + (p and 255) * 19) / 256
            levels[light.coerceIn(0, 255)]++
            count++
        }
    }
    fun level(share: Float): Int {
        var seen = 0
        for (i in 0..255) {
            seen += levels[i]
            if (seen >= count * share) return i
        }
        return 255
    }
    val low = level(0.01f)
    val high = level(0.99f)
    val contrast = (230f / (high - low).coerceAtLeast(1) - 1f).coerceIn(0f, 0.3f)
    val middle = (low + high) / 2f
    val bright = ((128f - middle) * (1f + contrast) / 255f * 0.6f).coerceIn(-0.2f, 0.2f)
    return mapOf(Param.CONTRAST to contrast, Param.BRIGHTNESS to bright, Param.SATURATION to 0.12f)
}

internal fun blocky(b: Bitmap): Bitmap =
    Bitmap.createScaledBitmap(b, 48, (48 * b.height / b.width).coerceAtLeast(1), true)

private val noise: Bitmap by lazy {
    val random = java.util.Random(7)
    val pixels = IntArray(256 * 256) {
        val v = random.nextInt(256)
        (110 shl 24) or (v shl 16) or (v shl 8) or v
    }
    Bitmap.createBitmap(pixels, 256, 256, Bitmap.Config.ARGB_8888)
}

private fun itemPaint(item: Item, width: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    textSize = item.size * width
    textAlign = Paint.Align.CENTER
    typeface = Typeface.create(item.font.family, Typeface.BOLD)
    color = item.colour
}

/** Width and height of an item in picture pixels, before it is turned. */
internal fun extent(item: Item, width: Float): Size {
    item.shape?.let {
        val stroke = item.line * width
        val height = if (it.isStraight) stroke * 6 else item.tall * width + stroke
        return Size(item.size * width + stroke, height)
    }
    val paint = itemPaint(item, width)
    val lines = item.text.split("\n")
    val pad = paint.textSize * 0.25f
    return Size(lines.maxOf { paint.measureText(it) } + 2 * pad, lines.size * paint.textSize * 1.2f + 2 * pad)
}

private fun drawShape(canvas: android.graphics.Canvas, item: Item, shape: Pen, w: Float, h: Float) {
    val x = item.centre.x * w
    val y = item.centre.y * h
    val half = item.size * w / 2
    val high = item.tall * w / 2
    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = item.colour
        alpha = (item.alpha * 255).toInt().coerceIn(0, 255)
        style = if (shape == Pen.FILL) Paint.Style.FILL else Paint.Style.STROKE
        strokeWidth = item.line * w
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    canvas.save()
    canvas.rotate(item.angle, x, y)
    val path = android.graphics.Path()
    when (shape) {
        Pen.BOX, Pen.FILL -> path.addRect(x - half, y - high, x + half, y + high, android.graphics.Path.Direction.CW)
        Pen.OVAL -> path.addOval(RectF(x - half, y - high, x + half, y + high), android.graphics.Path.Direction.CW)
        else -> {
            path.moveTo(x - half, y)
            path.lineTo(x + half, y)
            if (shape == Pen.ARROW) {
                // The head is part of the same path, so see-through arrows have no darker joint.
                val head = minOf(p.strokeWidth * 4, half * 1.5f)
                path.moveTo(x + half - head * cos(0.5f), y - head * sin(0.5f))
                path.lineTo(x + half, y)
                path.lineTo(x + half - head * cos(0.5f), y + head * sin(0.5f))
            }
        }
    }
    canvas.drawPath(path, p)
    canvas.restore()
}

private fun drawItem(canvas: android.graphics.Canvas, item: Item, w: Float, h: Float) {
    item.shape?.let {
        drawShape(canvas, item, it, w, h)
        return
    }
    val x = item.centre.x * w
    val y = item.centre.y * h
    val box = extent(item, w)
    val paint = itemPaint(item, w)
    val opacity = (item.alpha * 255).toInt().coerceIn(0, 255)
    val contrast = if (item.colour == BLACK) WHITE else BLACK
    canvas.save()
    canvas.rotate(item.angle, x, y)
    val layer = canvas.saveLayerAlpha(x - box.width, y - box.height, x + box.width, y + box.height, opacity)
    if (!item.sticker && item.style == TextStyle.LABEL) {
        val back = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = item.colour }
        val radius = paint.textSize * 0.3f
        canvas.drawRoundRect(x - box.width / 2, y - box.height / 2, x + box.width / 2, y + box.height / 2, radius, radius, back)
        paint.color = if (item.colour == WHITE) BLACK else WHITE
    }
    val lines = item.text.split("\n")
    val step = paint.textSize * 1.2f
    val first = y - step * (lines.size - 1) / 2 - (paint.ascent() + paint.descent()) / 2
    lines.forEachIndexed { i, line ->
        val base = first + i * step
        if (!item.sticker) {
            when (item.style) {
                TextStyle.SHADOW -> paint.setShadowLayer(paint.textSize / 8, 0f, paint.textSize / 24, contrast)
                TextStyle.OUTLINE -> {
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = paint.textSize / 8
                    paint.strokeJoin = Paint.Join.ROUND
                    paint.color = contrast
                    canvas.drawText(line, x, base, paint)
                    paint.style = Paint.Style.FILL
                    paint.color = item.colour
                }
                TextStyle.NEON -> {
                    paint.setShadowLayer(paint.textSize / 3, 0f, 0f, item.colour)
                    canvas.drawText(line, x, base, paint)
                    paint.color = WHITE
                }
                else -> Unit
            }
        }
        canvas.drawText(line, x, base, paint)
        if (item.style == TextStyle.NEON) paint.color = item.colour
    }
    canvas.restoreToCount(layer)
    canvas.restore()
}

private fun drawMark(canvas: android.graphics.Canvas, mark: DrawMark, blocks: Bitmap, w: Float, h: Float) {
    val pts = mark.points.map { android.graphics.PointF(it.x * w, it.y * h) }
    val a = pts.first()
    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = mark.colour
        alpha = (mark.alpha * 255).toInt().coerceIn(0, 255)
        style = Paint.Style.STROKE
        strokeWidth = mark.size * w
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    when (mark.pen) {
        Pen.MARKER -> { p.alpha = (mark.alpha * 110).toInt(); p.strokeWidth *= 3 }
        Pen.DASH -> p.pathEffect = DashPathEffect(floatArrayOf(p.strokeWidth * 2, p.strokeWidth * 2), 0f)
        Pen.ERASER -> { p.alpha = 255; p.strokeWidth *= 4; p.xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR) }
        Pen.BLUR -> {
            p.strokeWidth *= 5
            p.color = BLACK
            p.shader = BitmapShader(blocks, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
                setLocalMatrix(android.graphics.Matrix().apply { setScale(w / blocks.width, h / blocks.height) })
                if (Build.VERSION.SDK_INT >= 33) setFilterMode(BitmapShader.FILTER_MODE_NEAREST)
            }
        }
        else -> Unit
    }
    val path = android.graphics.Path().apply {
        moveTo(a.x, a.y)
        pts.drop(1).forEach { lineTo(it.x, it.y) }
        if (pts.size == 1) lineTo(a.x + 0.1f, a.y)
    }
    when (mark.pen) {
        Pen.BRUSH, Pen.MARKER, Pen.DASH, Pen.BLUR, Pen.ERASER -> canvas.drawPath(path, p)
        Pen.NEON -> {
            p.setShadowLayer(p.strokeWidth * 2, 0f, 0f, mark.colour)
            canvas.drawPath(path, p)
            p.clearShadowLayer()
            p.color = WHITE
            p.strokeWidth *= 0.4f
            canvas.drawPath(path, p)
        }
        // Arrows and shapes are items, drawn by drawShape.
        else -> Unit
    }
}

/** The whole upright picture with its colour changes, drawings, texts and stickers. */
internal fun drawPicture(canvas: android.graphics.Canvas, image: Bitmap, blocks: Bitmap, edit: PhotoEdit, plain: Boolean = false, mask: Bitmap? = null) {
    val w = image.width.toFloat()
    val h = image.height.toFloat()
    canvas.save()
    canvas.clipRect(0f, 0f, w, h)
    val cut = if (plain) null else edit.cut
    val see = if (cut == null) null else mask
    val back = cut?.back
    if (back != null) canvas.drawColor(back)
    // With a mask, the photo and its texture go on their own layer so only they are cut.
    val layer = if (see != null) canvas.saveLayer(0f, 0f, w, h, null) else -1
    fun straightened() {
        if (edit.straighten != 0f) {
            val a = Math.toRadians(abs(edit.straighten).toDouble())
            val cover = (Math.cos(a) + maxOf(w / h, h / w) * Math.sin(a)).toFloat()
            canvas.rotate(edit.straighten, w / 2, h / 2)
            canvas.scale(cover, cover, w / 2, h / 2)
        }
    }
    canvas.save()
    straightened()
    val paint = Paint(Paint.FILTER_BITMAP_FLAG)
    if (!plain) paint.colorFilter = ColorMatrixColorFilter(tones(edit))
    canvas.drawBitmap(image, 0f, 0f, paint)
    canvas.restore()
    fun applyMask() {
        if (see == null) return
        canvas.save()
        straightened()
        val keep = Paint(Paint.FILTER_BITMAP_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN) }
        canvas.drawBitmap(see, null, RectF(0f, 0f, w, h), keep)
        canvas.restore()
        canvas.restoreToCount(layer)
    }
    if (!plain) {
        val c = edit.crop
        val grain = edit.value(Param.GRAIN)
        if (grain > 0f) {
            val cell = (w / 1000f).coerceAtLeast(0.5f)
            val speckle = Paint().apply {
                shader = BitmapShader(noise, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT).apply {
                    setLocalMatrix(android.graphics.Matrix().apply { setScale(cell, cell) })
                }
                alpha = (grain * 160).toInt()
            }
            canvas.drawRect(0f, 0f, w, h, speckle)
        }
        val dark = edit.value(Param.VIGNETTE)
        if (dark > 0f) {
            val radius = (kotlin.math.hypot(c.width * w, c.height * h) / 2).coerceAtLeast(1f)
            val shade = Paint().apply {
                shader = RadialGradient(c.center.x * w, c.center.y * h, radius, intArrayOf(0, 0, (dark * 230).toInt() shl 24), floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP)
            }
            canvas.drawRect(c.left * w, c.top * h, c.right * w, c.bottom * h, shade)
        }
        applyMask()
        if (edit.marks.isNotEmpty()) {
            val layer = canvas.saveLayer(0f, 0f, w, h, null)
            edit.marks.forEach { drawMark(canvas, it, blocks, w, h) }
            canvas.restoreToCount(layer)
        }
        edit.items.forEach { drawItem(canvas, it, w, h) }
    }
    canvas.restore()
}

/** Space the frame adds around a kept part of [w] by [h] pixels: left, top, right, bottom. */
internal fun margins(edit: PhotoEdit, w: Float, h: Float): RectF {
    val m = minOf(w, h)
    val b = edit.frameSize * m
    return when (edit.frame) {
        FrameStyle.NONE, FrameStyle.LINE -> RectF()
        FrameStyle.SOLID, FrameStyle.ROUNDED, FrameStyle.DOUBLE -> RectF(b, b, b, b)
        FrameStyle.POLAROID -> RectF(b, b, b, b + m * 0.16f)
        FrameStyle.FILM -> (b + m * 0.05f).let { RectF(b / 3, it, b / 3, it) }
        FrameStyle.BLUR -> (maxOf(w, h) + 2 * b).let { side -> RectF((side - w) / 2, (side - h) / 2, (side - w) / 2, (side - h) / 2) }
    }
}

/** The finished picture, with the kept part's top left corner at 0,0. Used by screen and file. */
internal fun drawFramed(canvas: android.graphics.Canvas, image: Bitmap, blocks: Bitmap, edit: PhotoEdit, plain: Boolean = false, mask: Bitmap? = null) {
    val c = edit.crop
    val w = c.width * image.width
    val h = c.height * image.height
    val m = minOf(w, h)
    val space = margins(edit, w, h)
    val outer = RectF(-space.left, -space.top, w + space.right, h + space.bottom)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    canvas.save()
    canvas.clipRect(outer)
    if (edit.frame == FrameStyle.BLUR) {
        val soft = Bitmap.createScaledBitmap(blocks, 24, (24 * blocks.height / blocks.width).coerceAtLeast(1), true)
        val cover = maxOf(outer.width() / (c.width * soft.width), outer.height() / (c.height * soft.height))
        canvas.save()
        canvas.translate(outer.centerX(), outer.centerY())
        canvas.scale(cover, cover)
        canvas.translate(-c.center.x * soft.width, -c.center.y * soft.height)
        paint.colorFilter = ColorMatrixColorFilter(tones(edit))
        canvas.drawBitmap(soft, 0f, 0f, paint)
        paint.colorFilter = null
        canvas.restore()
        canvas.drawColor(0x33000000)
    } else if (edit.frame != FrameStyle.NONE && edit.frame != FrameStyle.LINE) {
        paint.color = if (edit.frame == FrameStyle.FILM) 0xFF111111.toInt() else edit.frameColour
        canvas.drawRect(outer, paint)
    }
    canvas.save()
    if (edit.frame == FrameStyle.ROUNDED) {
        val radius = m * 0.08f
        canvas.clipPath(android.graphics.Path().apply { addRoundRect(RectF(0f, 0f, w, h), radius, radius, android.graphics.Path.Direction.CW) })
    } else {
        canvas.clipRect(0f, 0f, w, h)
    }
    canvas.translate(-c.left * image.width, -c.top * image.height)
    drawPicture(canvas, image, blocks, edit, plain, mask)
    canvas.restore()
    paint.color = edit.frameColour
    paint.style = Paint.Style.STROKE
    paint.strokeWidth = (m * 0.006f).coerceAtLeast(1f)
    if (edit.frame == FrameStyle.LINE) {
        val inset = edit.frameSize * m
        canvas.drawRect(inset, inset, w - inset, h - inset, paint)
    }
    if (edit.frame == FrameStyle.DOUBLE) {
        val gap = edit.frameSize * m * 0.45f
        paint.color = if (edit.frameColour == BLACK) WHITE else BLACK
        canvas.drawRect(-gap, -gap, w + gap, h + gap, paint)
    }
    paint.style = Paint.Style.FILL
    if (edit.frame == FrameStyle.FILM) {
        paint.color = 0xFFEDEDED.toInt()
        val hole = m * 0.025f
        var x = hole
        while (x < w) {
            for (y in listOf(-space.top / 2 - hole / 2, h + space.bottom / 2 - hole / 2)) {
                canvas.drawRoundRect(x, y, x + hole * 0.7f, y + hole, hole / 5, hole / 5, paint)
            }
            x += hole * 1.8f
        }
    }
    if (edit.frame == FrameStyle.POLAROID && edit.caption.isNotBlank()) {
        paint.color = if (edit.frameColour == BLACK) WHITE else BLACK
        paint.textSize = m * 0.08f
        paint.textAlign = Paint.Align.CENTER
        paint.typeface = Typeface.create("cursive", Typeface.BOLD)
        val room = w / paint.measureText(edit.caption).coerceAtLeast(1f)
        if (room < 1f) paint.textSize *= room
        canvas.drawText(edit.caption, w / 2, h + space.bottom / 2 - (paint.ascent() + paint.descent()) / 2, paint)
    }
    canvas.restore()
}
