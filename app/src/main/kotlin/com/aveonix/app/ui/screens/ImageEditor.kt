package com.aveonix.app.ui.screens

import com.aveonix.app.ui.RulerBar
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.MediaScannerConnection
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateRotation
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aveonix.app.R
import com.aveonix.app.ui.icons.Glyphs
import com.aveonix.core.FileEntry
import java.io.File
import com.aveonix.core.OpJournal
import com.aveonix.core.SafeSave
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.graphics.ColorMatrix as ScreenMatrix

private val Accent = Color(0xFF3B82F6)
private val Quiet = Color(0xFF1C1C20)
private val Panel = Color(0xFF101013)
private val Grey = Color(0xFF8A8A92)

private enum class Tool(val label: String, val icon: ImageVector) {
    CROP("Crop", Glyphs.Crop), ADJUST("Adjust", Glyphs.Sliders), FILTERS("Filters", Glyphs.Wand),
    CUTOUT("Cut out", Glyphs.Scissors), DRAW("Draw", Glyphs.Brush), TEXT("Text", Glyphs.Type), STICKER("Sticker", Glyphs.Sticker),
    FRAME("Frame", Glyphs.Frame), EXPORT("Export", Glyphs.Save),
}

private enum class Grip { REMOVE, TURN, STRETCH }

internal val Stickers = listOf(
    "😀", "😂", "😍", "😎", "🥳", "😭", "🤔", "😴", "👍", "👏", "🙏", "💪", "❤️", "💔", "🔥", "✨",
    "⭐", "🎉", "🎂", "🎁", "🎄", "🎵", "👑", "💯", "✅", "❌", "❗", "❓", "➡️", "⬅️", "📍", "☀️",
    "🌙", "🌈", "🌸", "🍀", "🐶", "🐱", "⚽", "🚗", "✈️", "📷", "💡", "💰",
)

/** The picture as software pixels, upright, at most 4096 on its long side. */
private fun open(path: String): Bitmap? = runCatching {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(File(path))) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val long = maxOf(info.size.width, info.size.height)
            if (long > 4096) {
                decoder.setTargetSize(
                    (info.size.width * 4096 / long).coerceAtLeast(1),
                    (info.size.height * 4096 / long).coerceAtLeast(1),
                )
            }
        }
    } else {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, options)
        options.inSampleSize = 1
        while (maxOf(options.outWidth, options.outHeight) / options.inSampleSize > 4096) options.inSampleSize *= 2
        options.inJustDecodeBounds = false
        BitmapFactory.decodeFile(path, options)
    }
}.getOrNull()

private fun turned(source: Bitmap, turns: Int, mirrored: Boolean): Bitmap {
    if (turns == 0 && !mirrored) return source
    val matrix = Matrix().apply {
        postRotate(turns * 90f)
        if (mirrored) postScale(-1f, 1f)
    }
    return Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
}

/** Writes a new file beside the original and never overwrites one. */
private fun save(
    source: Bitmap, path: String, edit: PhotoEdit, format: String, quality: Int,
    journal: OpJournal, shrunk: () -> Unit,
): File? = runCatching<File?> {
    val upright = turned(source, edit.turns, edit.mirrored)
    val w = (edit.crop.width * upright.width).coerceAtLeast(1f)
    val h = (edit.crop.height * upright.height).coerceAtLeast(1f)
    val space = margins(edit, w, h)
    val s = edit.scale / 100f
    val out = Bitmap.createBitmap(
        ((w + space.left + space.right) * s).roundToInt().coerceAtLeast(1),
        ((h + space.top + space.bottom) * s).roundToInt().coerceAtLeast(1),
        Bitmap.Config.ARGB_8888,
    )
    val canvas = android.graphics.Canvas(out)
    canvas.scale(s, s)
    canvas.translate(space.left, space.top)
    val mask = edit.cut?.let { cut -> brushed(if (cut.auto) backgroundMask(upright, cut.strength) else solidMask(upright), cut.strokes) }
    drawFramed(canvas, upright, blocky(upright), edit, mask = mask)
    val original = File(path)
    // JPG cannot hold see-through parts, so those are saved as PNG.
    val seeThrough = edit.cut != null && edit.cut.back == null
    val type = when {
        seeThrough && format != "WEBP" -> "png"
        format == "Auto" -> if (source.hasAlpha()) "png" else "jpg"
        else -> format.lowercase()
    }
    @Suppress("DEPRECATION")
    val encoder = when (type) { "png" -> Bitmap.CompressFormat.PNG; "webp" -> Bitmap.CompressFormat.WEBP; else -> Bitmap.CompressFormat.JPEG }
    SafeSave.publish(original.parentFile!!, "${original.nameWithoutExtension} (edited).$type", journal) { part ->
        part.outputStream().use { out.compress(encoder, quality, it) }
    }
}.getOrElse {
    // Too big for this phone's memory: try again at half the size.
    if (it is OutOfMemoryError && edit.scale > 25) {
        shrunk()
        save(source, path, edit.copy(scale = edit.scale / 2), format, quality, journal, shrunk)
    } else null
}

/** The crop shape in picture fractions, as large as fits and centred. */
private fun shaped(ratio: Float, width: Int, height: Int): Rect {
    val r = ratio * height / width
    val w = if (r >= 1f) 1f else r
    val h = if (r >= 1f) 1f / r else 1f
    return Rect((1f - w) / 2, (1f - h) / 2, (1f + w) / 2, (1f + h) / 2)
}

@Composable
fun ImageEditor(entry: FileEntry, onClose: () -> Unit, onSaved: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var loaded by remember { mutableStateOf(false) }
    val source by produceState<Bitmap?>(null, entry.path) {
        value = withContext(Dispatchers.IO) { open(entry.path) }
        loaded = true
    }
    val small = remember(source) {
        source?.let {
            val s = minOf(1f, 1440f / maxOf(it.width, it.height))
            Bitmap.createScaledBitmap(it, (it.width * s).roundToInt().coerceAtLeast(1), (it.height * s).roundToInt().coerceAtLeast(1), true)
        }
    }
    var edit by remember { mutableStateOf(PhotoEdit()) }
    var settled by remember { mutableStateOf(PhotoEdit()) }
    var past by remember { mutableStateOf(listOf<PhotoEdit>()) }
    var future by remember { mutableStateOf(listOf<PhotoEdit>()) }
    var tool by remember { mutableStateOf(Tool.CROP) }
    var ratio by remember { mutableStateOf<Float?>(null) }
    var param by remember { mutableStateOf(Param.EXPOSURE) }
    var pen by remember { mutableStateOf(Pen.BRUSH) }
    var colour by remember { mutableStateOf(0xFFFF453A.toInt()) }
    var penSize by remember { mutableStateOf(0.008f) }
    var penAlpha by remember { mutableStateOf(1f) }
    var restoring by remember { mutableStateOf(false) }
    var rubber by remember { mutableStateOf(0.06f) }
    var selected by remember { mutableStateOf<Long?>(null) }
    var nextId by remember { mutableStateOf(1L) }
    var zoom by remember { mutableStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    var format by remember { mutableStateOf("Auto") }
    var quality by remember { mutableStateOf(95f) }
    var comparing by remember { mutableStateOf(false) }
    // The id of the text being typed: 0 is a new text, -1 is the frame caption.
    var typing by remember { mutableStateOf<Long?>(null) }
    var exporting by remember { mutableStateOf(false) }
    val cancel = remember { java.util.concurrent.atomic.AtomicBoolean(false) }
    var confirm by remember { mutableStateOf(false) }
    var asking by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val shown = remember(small, edit.turns, edit.mirrored) { small?.let { turned(it, edit.turns, edit.mirrored) } }
    val blocks = remember(shown) { shown?.let { blocky(it) } }
    val changed = edit != PhotoEdit()
    // The automatic cut is worked out away from the screen; brush strokes are then laid on top.
    val auto = edit.cut?.auto
    val strength = edit.cut?.strength
    val base by produceState<Bitmap?>(null, shown, auto, strength) {
        val image = shown
        if (image == null || auto == null || strength == null) value = null
        else {
            delay(120)
            value = withContext(Dispatchers.Default) { if (auto) backgroundMask(image, strength) else solidMask(image) }
        }
    }
    val strokes = edit.cut?.strokes
    val mask = remember(base, strokes) { base?.let { brushed(it, strokes.orEmpty()) } }
    val chosen = edit.items.firstOrNull { it.id == selected }

    /** Call after a finished change, so that it can be undone. */
    fun keep() {
        if (edit == settled) return
        past = (past + settled).takeLast(60)
        future = emptyList()
        settled = edit
    }
    fun change(next: PhotoEdit) { edit = next; keep() }
    fun undo() {
        val last = past.lastOrNull() ?: return
        future = future + edit
        past = past.dropLast(1)
        edit = last
        settled = last
    }
    fun redo() {
        val next = future.lastOrNull() ?: return
        past = past + edit
        future = future.dropLast(1)
        edit = next
        settled = next
    }
    fun update(id: Long, map: (Item) -> Item) {
        edit = edit.copy(items = edit.items.map { if (it.id == id) map(it) else it })
    }
    fun add(text: String, sticker: Boolean) {
        val image = shown ?: return
        // Start at a size that suits the kept part of the picture.
        val start = edit.crop.width * if (sticker) 0.18f else 0.09f
        val item = Item(nextId, text, edit.crop.center, start.coerceAtLeast(12f / image.width), sticker = sticker)
        selected = nextId
        nextId++
        change(edit.copy(items = edit.items + item))
    }
    /** Turns or mirrors the view, carrying the drawings, texts and stickers along. */
    fun move(turns: Int, mirrored: Boolean, spin: Float, map: (Offset) -> Offset) {
        val image = shown ?: return
        // Sizes are fractions of the width, which changes on a quarter turn.
        val fit = if (spin != 0f) image.width.toFloat() / image.height else 1f
        val cut = edit.cut?.let { c -> c.copy(strokes = c.strokes.map { it.copy(points = it.points.map(map), size = it.size * fit) }) }
        change(
            edit.copy(
                turns = turns % 4, mirrored = mirrored, crop = WholePicture, cut = cut,
                marks = edit.marks.map { m -> m.copy(points = m.points.map(map), size = m.size * fit) },
                items = edit.items.map {
                    // A mirrored arrow points the other way; mirrored text stays readable.
                    val angle = when {
                        spin != 0f -> it.angle + spin
                        it.shape?.isStraight == true -> 180f - it.angle
                        else -> -it.angle
                    }
                    it.copy(centre = map(it.centre), size = it.size * fit, tall = it.tall * fit, line = it.line * fit, angle = angle)
                },
            ),
        )
        ratio = null
    }
    fun pick(next: Tool) {
        tool = next
        zoom = 1f
        pan = Offset.Zero
        selected = null
    }
    fun close() {
        if (!saving) { if (changed) asking = true else onClose() }
    }
    BackHandler { close() }

    var draft by remember { mutableStateOf<PhotoEdit?>(null) }
    LaunchedEffect(entry.path) { draft = withContext(Dispatchers.IO) { PhotoDrafts.load(context, entry.path) } }
    // Every finished change is kept until the picture is saved or discarded.
    LaunchedEffect(settled) {
        withContext(Dispatchers.IO) {
            if (settled != PhotoEdit()) PhotoDrafts.save(context, entry.path, settled)
            else if (future.isNotEmpty()) PhotoDrafts.delete(context, entry.path)
        }
    }
    draft?.takeIf { source != null }?.let { found ->
        AlertDialog(
            onDismissRequest = {},
            title = { Text("Continue your last edit?") },
            confirmButton = {
                com.aveonix.app.ui.IconAct({
                    edit = found
                    settled = found
                    nextId = (found.items.maxOfOrNull { it.id } ?: 0L) + 1
                    draft = null
                }, label = "Continue")
            },
            dismissButton = { com.aveonix.app.ui.IconAct({ PhotoDrafts.delete(context, entry.path); draft = null }, label = "Start over") },
        )
    }

    Column(Modifier.fillMaxSize().background(Color.Black).pointerInput(Unit) { detectTapGestures { } }.safeDrawingPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            com.aveonix.app.ui.WordButton({ close() }, Glyphs.Close, stringResource(R.string.close), tint = Color.White)
            com.aveonix.app.ui.WordButton({ undo() }, Glyphs.Undo, "Undo", enabled = past.isNotEmpty(), tint = if (past.isEmpty()) Grey else Color.White)
            com.aveonix.app.ui.WordButton({ redo() }, Glyphs.Redo, "Redo", enabled = future.isNotEmpty(), tint = if (future.isEmpty()) Grey else Color.White)
            Spacer(Modifier.weight(1f))
            TextButton(
                { change(PhotoEdit()); ratio = null; selected = null }, enabled = changed && !saving,
                colors = ButtonDefaults.textButtonColors(contentColor = Color.White, disabledContentColor = Grey),
            ) { Text(stringResource(R.string.edit_reset)) }
            ExportButton(enabled = !saving && source != null) { exporting = true }
        }
        Box(Modifier.weight(1f).fillMaxWidth().clipToBounds().padding(8.dp), Alignment.Center) {
            val picture = shown
            val pixels = blocks
            if (picture == null || pixels == null) {
                if (loaded) Icon(Glyphs.Image, entry.name, Modifier.size(64.dp), tint = Color.White)
                else CircularProgressIndicator(color = Color.White)
            } else {
                /** Scale, screen position of the shown part's corner, and that part in picture pixels. */
                fun view(width: Float, height: Float): Triple<Float, Offset, Rect> {
                    val cropping = tool == Tool.CROP
                    val c = if (cropping) WholePicture else edit.crop
                    val part = Rect(c.left * picture.width, c.top * picture.height, c.right * picture.width, c.bottom * picture.height)
                    val space = if (cropping) android.graphics.RectF() else margins(edit, part.width, part.height)
                    val totalWidth = part.width + space.left + space.right
                    val totalHeight = part.height + space.top + space.bottom
                    val s = minOf(width / totalWidth, height / totalHeight) * zoom
                    val origin = Offset((width - totalWidth * s) / 2 + space.left * s, (height - totalHeight * s) / 2 + space.top * s)
                    return Triple(s, origin + pan, part)
                }
                Canvas(
                    Modifier.fillMaxSize().pointerInput(picture) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val width = size.width.toFloat()
                            val height = size.height.toFloat()
                            val (s, origin, part) = view(width, height)
                            fun at(p: Offset) = Offset((part.left + (p.x - origin.x) / s) / picture.width, (part.top + (p.y - origin.y) / s) / picture.height)
                            fun onScreen(f: Offset) = origin + Offset(f.x * picture.width - part.left, f.y * picture.height - part.top) * s
                            val start = at(down.position)
                            val cutting = tool == Tool.CUTOUT && edit.cut != null
                            val drawing = tool == Tool.DRAW
                            val cropping = tool == Tool.CROP
                            var corner: Offset? = null
                            var grip: Grip? = null
                            var target: Item? = null
                            var wasChosen = false
                            var stroke = false
                            var pinched = false
                            var moved = false
                            var shapeId: Long? = null
                            fun hits(item: Item): Boolean {
                                val box = extent(item, picture.width.toFloat())
                                val local = turn(down.position - onScreen(item.centre), -item.angle)
                                return abs(local.x) <= maxOf(box.width * s / 2, 24.dp.toPx()) && abs(local.y) <= maxOf(box.height * s / 2, 24.dp.toPx())
                            }
                            if (cropping) {
                                val c = edit.crop
                                corner = listOf(c.topLeft, c.topRight, c.bottomLeft, c.bottomRight)
                                    .firstOrNull { (onScreen(it) - down.position).getDistance() < 40.dp.toPx() }
                            } else if (!cutting) {
                                val current = edit.items.firstOrNull { it.id == selected }
                                if (current != null) {
                                    val half = halves(current, picture.width.toFloat(), s, 30.dp.toPx())
                                    fun near(x: Float, y: Float) =
                                        (onScreen(current.centre) + turn(Offset(x, y), current.angle) - down.position).getDistance() < 24.dp.toPx()
                                    grip = when {
                                        near(-half.x, -half.y) -> Grip.REMOVE
                                        near(half.x, -half.y) -> Grip.TURN
                                        near(half.x, half.y) -> Grip.STRETCH
                                        else -> null
                                    }
                                    if (grip != null) target = current
                                }
                                if (grip == null) {
                                    // While drawing freehand, only the shape already chosen can be grabbed.
                                    target = edit.items.lastOrNull {
                                        hits(it) && (!drawing || (it.shape != null && (pen.isShape || it.id == selected)))
                                    }
                                    wasChosen = target != null && target?.id == selected
                                    target?.let { selected = it.id }
                                }
                            }
                            val freehand = (drawing || cutting) && target == null
                            /** Adds a point to the current rubbing stroke, or starts one. */
                            fun rub(point: Offset, fresh: Boolean) {
                                val cut = edit.cut ?: return
                                val spot = unstraighten(point, edit.straighten, picture.width.toFloat(), picture.height.toFloat())
                                val strokes = if (fresh) cut.strokes + CutStroke(restoring, listOf(spot), rubber)
                                else cut.strokes.dropLast(1) + cut.strokes.last().let { it.copy(points = it.points + spot) }
                                edit = edit.copy(cut = cut.copy(strokes = strokes))
                            }
                            if (freehand) selected = null
                            while (true) {
                                val event = awaitPointerEvent()
                                val fingers = event.changes.count { it.pressed }
                                if (fingers == 0) break
                                if (fingers >= 2 && !cropping) {
                                    if (!pinched && stroke) {
                                        edit = if (cutting) edit.copy(cut = edit.cut?.let { it.copy(strokes = it.strokes.dropLast(1)) })
                                        else if (shapeId != null) edit.copy(items = edit.items.filter { it.id != shapeId })
                                        else edit.copy(marks = edit.marks.dropLast(1))
                                        selected = null
                                        stroke = false
                                    }
                                    pinched = true
                                    val grow = event.calculateZoom()
                                    val spin = event.calculateRotation()
                                    val shift = event.calculatePan()
                                    val id = selected
                                    if (id != null) {
                                        update(id) {
                                            it.copy(
                                                size = (it.size * grow).coerceIn(0.015f, 1.5f), tall = (it.tall * grow).coerceAtMost(1.5f),
                                                angle = it.angle + spin,
                                                centre = it.centre + Offset(shift.x / (picture.width * s), shift.y / (picture.height * s)),
                                            )
                                        }
                                    } else {
                                        val next = (zoom * grow).coerceIn(1f, 8f)
                                        val middle = event.calculateCentroid() - Offset(width / 2, height / 2)
                                        pan = if (next == 1f) Offset.Zero else middle - (middle - pan) * (next / zoom) + shift
                                        zoom = next
                                    }
                                    event.changes.forEach { it.consume() }
                                    continue
                                }
                                if (pinched) continue
                                val change = event.changes.firstOrNull { it.id == down.id } ?: continue
                                if (!moved && (change.position - down.position).getDistance() < viewConfiguration.touchSlop) continue
                                val delta = if (moved) change.position - change.previousPosition else change.position - down.position
                                moved = true
                                change.consume()
                                val dx = delta.x / (picture.width * s)
                                val dy = delta.y / (picture.height * s)
                                val item = target
                                val total = change.position - down.position
                                if (freehand && cutting) {
                                    if (!stroke) {
                                        rub(start, true)
                                        stroke = true
                                    }
                                    rub(at(change.position), false)
                                } else if (freehand && pen.isShape) {
                                    // Drag from one end (or corner) to the other; the result stays adjustable.
                                    if (!stroke) {
                                        shapeId = nextId++
                                        selected = shapeId
                                        stroke = true
                                    }
                                    val id = shapeId ?: continue
                                    val straight = pen.isStraight
                                    val length = if (straight) total.getDistance() else abs(total.x)
                                    val middle = at(down.position + total / 2f)
                                    val shape = Item(
                                        id, "", middle, (length / s / picture.width).coerceAtLeast(0.015f), colour,
                                        angle = if (straight) Math.toDegrees(atan2(total.y, total.x).toDouble()).toFloat() else 0f,
                                        alpha = penAlpha, shape = pen, line = penSize,
                                        tall = if (straight) 0f else (abs(total.y) / s / picture.width).coerceAtLeast(0.015f),
                                    )
                                    edit = edit.copy(items = edit.items.filter { it.id != id } + shape)
                                } else if (freehand) {
                                    if (!stroke) {
                                        edit = edit.copy(marks = edit.marks + DrawMark(pen, listOf(start), colour, penSize, penAlpha))
                                        stroke = true
                                    }
                                    val last = edit.marks.last()
                                    edit = edit.copy(marks = edit.marks.dropLast(1) + last.copy(points = last.points + at(change.position)))
                                } else if (cropping) {
                                    val c = edit.crop
                                    val held = corner
                                    if (held == null) {
                                        edit = edit.copy(crop = c.translate(dx.coerceIn(-c.left, 1f - c.right), dy.coerceIn(-c.top, 1f - c.bottom)))
                                    } else {
                                        val onLeft = abs(held.x - c.left) < abs(held.x - c.right)
                                        val onTop = abs(held.y - c.top) < abs(held.y - c.bottom)
                                        val fixedX = if (onLeft) c.right else c.left
                                        val fixedY = if (onTop) c.bottom else c.top
                                        val roomX = if (onLeft) fixedX else 1f - fixedX
                                        val roomY = if (onTop) fixedY else 1f - fixedY
                                        var w = (c.width + if (onLeft) -dx else dx).coerceIn(minOf(0.1f, roomX), roomX)
                                        var h = (c.height + if (onTop) -dy else dy).coerceIn(minOf(0.1f, roomY), roomY)
                                        ratio?.let {
                                            val r = it * picture.height / picture.width
                                            w = minOf(w, roomY * r)
                                            h = w / r
                                        }
                                        val x = if (onLeft) fixedX - w else fixedX
                                        val y = if (onTop) fixedY - h else fixedY
                                        edit = edit.copy(crop = Rect(x, y, x + w, y + h))
                                        corner = Offset(if (onLeft) x else x + w, if (onTop) y else y + h)
                                    }
                                } else if (item != null) {
                                    val centre = onScreen(item.centre)
                                    val from = down.position - centre
                                    val to = change.position - centre
                                    when (grip) {
                                        Grip.REMOVE -> Unit
                                        Grip.TURN -> {
                                            val spin = Math.toDegrees((atan2(to.y, to.x) - atan2(from.y, from.x)).toDouble()).toFloat()
                                            update(item.id) { it.copy(angle = item.angle + spin) }
                                        }
                                        Grip.STRETCH -> if (item.shape != null) {
                                            // The opposite end or corner stays put while this one is pulled.
                                            val local = turn(total, -item.angle) / s
                                            val w = picture.width.toFloat()
                                            val length = (item.size * w + local.x).coerceIn(0.015f * w, 1.5f * w)
                                            val high = if (item.shape.isStraight) 0f else (item.tall * w + local.y).coerceIn(0.015f * w, 1.5f * w)
                                            val shift = turn(Offset(length - item.size * w, high - item.tall * w) / 2f, item.angle)
                                            update(item.id) {
                                                it.copy(
                                                    size = length / w, tall = high / w,
                                                    centre = item.centre + Offset(shift.x / picture.width, shift.y / picture.height),
                                                )
                                            }
                                        } else {
                                            val grow = to.getDistance() / from.getDistance().coerceAtLeast(1f)
                                            update(item.id) { it.copy(size = (item.size * grow).coerceIn(0.015f, 1.5f)) }
                                        }
                                        null -> update(item.id) { it.copy(centre = it.centre + Offset(dx, dy)) }
                                    }
                                } else if (zoom > 1f) {
                                    pan += delta
                                }
                            }
                            if (!moved && !pinched) {
                                val item = target
                                if (grip == Grip.REMOVE && item != null) {
                                    edit = edit.copy(items = edit.items.filter { it.id != item.id })
                                    selected = null
                                } else if (freehand && cutting) {
                                    rub(start, true)
                                } else if (freehand) {
                                    // A tap picks up a shape under the finger, otherwise freehand pens leave a dot.
                                    val shape = edit.items.lastOrNull { it.shape != null && hits(it) }
                                    if (shape != null) selected = shape.id
                                    else if (!pen.isShape) edit = edit.copy(marks = edit.marks + DrawMark(pen, listOf(start), colour, penSize, penAlpha))
                                } else if (!cropping) {
                                    if (item == null) {
                                        selected = null
                                    } else if (grip == null) {
                                        val home = if (item.shape != null) Tool.DRAW else if (item.sticker) Tool.STICKER else Tool.TEXT
                                        tool = home
                                        if (wasChosen && home == Tool.TEXT) typing = item.id
                                    }
                                }
                            }
                            keep()
                        }
                    },
                ) {
                    val cropping = tool == Tool.CROP
                    val (s, origin, part) = view(this.size.width, this.size.height)
                    if (!comparing && edit.cut != null && edit.cut?.back == null && (edit.frame == FrameStyle.NONE || cropping)) {
                        // Squares behind show which parts are see-through.
                        val tile = 10.dp.toPx()
                        val wide = part.width * s
                        val tall = part.height * s
                        var row = 0
                        while (row * tile < tall) {
                            var column = 0
                            while (column * tile < wide) {
                                drawRect(
                                    if ((row + column) % 2 == 0) Color(0xFF3A3A40) else Color(0xFF26262B),
                                    origin + Offset(column * tile, row * tile),
                                    Size(minOf(tile, wide - column * tile), minOf(tile, tall - row * tile)),
                                )
                                column++
                            }
                            row++
                        }
                    }
                    drawIntoCanvas {
                        val canvas = it.nativeCanvas
                        canvas.save()
                        canvas.translate(origin.x, origin.y)
                        canvas.scale(s, s)
                        if (cropping) drawPicture(canvas, picture, pixels, edit, comparing, mask)
                        else drawFramed(canvas, picture, pixels, if (comparing) edit.copy(frame = FrameStyle.NONE) else edit, comparing, mask)
                        canvas.restore()
                    }
                    if (cropping) {
                        val w = picture.width * s
                        val h = picture.height * s
                        val c = edit.crop
                        val box = Rect(origin.x + c.left * w, origin.y + c.top * h, origin.x + c.right * w, origin.y + c.bottom * h)
                        val shade = Color.Black.copy(alpha = 0.6f)
                        drawRect(shade, origin, Size(w, box.top - origin.y))
                        drawRect(shade, Offset(origin.x, box.bottom), Size(w, origin.y + h - box.bottom))
                        drawRect(shade, Offset(origin.x, box.top), Size(box.left - origin.x, box.height))
                        drawRect(shade, Offset(box.right, box.top), Size(origin.x + w - box.right, box.height))
                        drawRect(Color.White, box.topLeft, box.size, style = Stroke(1.dp.toPx()))
                        for (i in 1..2) {
                            val x = box.left + box.width * i / 3
                            val y = box.top + box.height * i / 3
                            drawLine(Color.White.copy(alpha = 0.4f), Offset(x, box.top), Offset(x, box.bottom))
                            drawLine(Color.White.copy(alpha = 0.4f), Offset(box.left, y), Offset(box.right, y))
                        }
                        listOf(box.topLeft, box.topRight, box.bottomLeft, box.bottomRight).forEach { drawCircle(Color.White, 7.dp.toPx(), it) }
                    } else if (chosen != null && !comparing) {
                        val centre = origin + Offset(chosen.centre.x * picture.width - part.left, chosen.centre.y * picture.height - part.top) * s
                        val half = halves(chosen, picture.width.toFloat(), s, 30.dp.toPx())
                        val points = listOf(Offset(-half.x, -half.y), Offset(half.x, -half.y), Offset(half.x, half.y), Offset(-half.x, half.y))
                            .map { centre + turn(it, chosen.angle) }
                        points.indices.forEach { drawLine(Color.White, points[it], points[(it + 1) % 4], 1.5.dp.toPx()) }
                        val r = 5.dp.toPx()
                        val pen = 2.dp.toPx()
                        // Top left removes.
                        drawCircle(Color(0xFFE5484D), 11.dp.toPx(), points[0])
                        drawLine(Color.White, points[0] + Offset(-r, -r) * 0.8f, points[0] + Offset(r, r) * 0.8f, pen)
                        drawLine(Color.White, points[0] + Offset(-r, r) * 0.8f, points[0] + Offset(r, -r) * 0.8f, pen)
                        // Top right turns.
                        drawCircle(Accent, 11.dp.toPx(), points[1])
                        drawArc(Color.White, -30f, 280f, false, points[1] - Offset(r, r), Size(r * 2, r * 2), style = Stroke(pen))
                        drawCircle(Color.White, pen, points[1] + turn(Offset(r, 0f), -30f))
                        // Bottom right lengthens or resizes.
                        drawCircle(Accent, 11.dp.toPx(), points[2])
                        drawLine(Color.White, points[2] + Offset(-r, -r) * 0.8f, points[2] + Offset(r, r) * 0.8f, pen)
                        drawCircle(Color.White, pen * 1.3f, points[2] + Offset(-r, -r) * 0.8f)
                        drawCircle(Color.White, pen * 1.3f, points[2] + Offset(r, r) * 0.8f)
                    }
                }
                if (zoom > 1f) {
                    Box(Modifier.align(Alignment.TopEnd)) { Pill("Fit ${(zoom * 100).roundToInt()}%") { zoom = 1f; pan = Offset.Zero } }
                }
            }
            if (saving) Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator(color = Accent)
                com.aveonix.app.ui.IconAct({ confirm = true }, label = "Cancel")
            }
            // Bottom right corner of the preview area.
            Box(
                Modifier.align(Alignment.BottomEnd).size(40.dp).clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.55f)).pointerInput(Unit) {
                        detectTapGestures(onPress = { comparing = true; tryAwaitRelease(); comparing = false })
                    },
                Alignment.Center,
            ) { Icon(Glyphs.Eye, "Hold to see the original", Modifier.size(22.dp), tint = if (comparing) Accent else Color.White) }
        }
        if (failed) Text(stringResource(R.string.edit_failed), color = Color(0xFFFF8A80))
        Column(
            Modifier.fillMaxWidth().height(184.dp).clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)).background(Panel)
                .verticalScroll(rememberScrollState()).padding(vertical = 8.dp),
            Arrangement.spacedBy(2.dp), Alignment.CenterHorizontally,
        ) {
            val picture = shown
            val pixels = blocks
            when (tool) {
                Tool.CROP -> {
                    Slide("Straighten ${edit.straighten.roundToInt()}°", edit.straighten, -20f..20f, { keep() }) { edit = edit.copy(straighten = it) }
                    Pills {
                        Pill("Left", icon = Glyphs.TurnLeft) { move(edit.turns + if (edit.mirrored) 1 else 3, edit.mirrored, -90f) { Offset(it.y, 1f - it.x) } }
                        Pill("Right", icon = Glyphs.Rotate) { move(edit.turns + if (edit.mirrored) 3 else 1, edit.mirrored, 90f) { Offset(1f - it.y, it.x) } }
                        Pill("Mirror", icon = Glyphs.Flip) { move(edit.turns, !edit.mirrored, 0f) { Offset(1f - it.x, it.y) } }
                    }
                    Pills {
                        listOf(
                            "Free" to null, "Original" to picture?.let { it.width.toFloat() / it.height }, "1:1" to 1f, "4:5" to 0.8f,
                            "3:4" to 0.75f, "4:3" to 4f / 3, "3:2" to 1.5f, "16:9" to 16f / 9, "9:16" to 9f / 16,
                        ).forEach { (name, value) ->
                            Pill(name, ratio == value) {
                                ratio = value
                                if (picture != null) change(edit.copy(crop = value?.let { shaped(it, picture.width, picture.height) } ?: WholePicture))
                            }
                        }
                    }
                }
                Tool.ADJUST -> {
                    Slide(param.label, edit.value(param), param.low..param.high, { keep() }) {
                        edit = edit.copy(values = if (it == 0f) edit.values - param else edit.values + (param to it))
                    }
                    Pills { Param.entries.forEach { Pill(it.label, param == it, edit.value(it) != 0f) { param = it } } }
                    Pills {
                        Pill("Auto enhance", icon = Glyphs.Sparkles) { picture?.let { change(edit.copy(values = edit.values + autoValues(it))) } }
                        Pill("Clear ${param.label.lowercase()}", icon = Glyphs.Close) { change(edit.copy(values = edit.values - param)) }
                    }
                }
                Tool.FILTERS -> {
                    if (edit.look != Look.NONE) {
                        Slide("Strength", edit.strength, 0f..1f, { keep() }) { edit = edit.copy(strength = it) }
                    }
                    Pills {
                        Look.entries.forEach { look ->
                            Column(Modifier.clickable { change(edit.copy(look = look, strength = 1f)) }, horizontalAlignment = Alignment.CenterHorizontally) {
                                picture?.let {
                                    Image(
                                        it.asImageBitmap(), null,
                                        Modifier.size(68.dp).clip(RoundedCornerShape(14.dp))
                                            .border(2.dp, if (edit.look == look) Accent else Color.Transparent, RoundedCornerShape(14.dp)),
                                        contentScale = ContentScale.Crop,
                                        colorFilter = ColorFilter.colorMatrix(ScreenMatrix(tones(PhotoEdit(), look))),
                                    )
                                }
                                Text(look.label, color = if (edit.look == look) Accent else Color.White, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
                Tool.CUTOUT -> {
                    val cut = edit.cut
                    if (cut == null) {
                        Pills { Pill("Remove background", true, icon = Glyphs.Wand) { change(edit.copy(cut = Cutout())) } }
                        Pills { Pill("Rub it out by hand", icon = Glyphs.Brush) { change(edit.copy(cut = Cutout(auto = false))) } }
                        Text("Auto works best on plain, even backgrounds", color = Grey, style = MaterialTheme.typography.labelSmall)
                    } else {
                        Pills {
                            Pill("Erase", !restoring) { restoring = false }
                            Pill("Bring back", restoring) { restoring = true }
                            Pill("Keep original", icon = Glyphs.Close) { change(edit.copy(cut = null)) }
                        }
                        if (cut.auto) {
                            Slide("Strength", cut.strength, 0.05f..1f, { keep() }) { edit = edit.copy(cut = cut.copy(strength = it)) }
                        }
                        Slide("Brush size", rubber, 0.01f..0.2f, {}) { rubber = it }
                        Pills { Pill("See-through", cut.back == null) { change(edit.copy(cut = cut.copy(back = null))) } }
                        Dots(cut.back ?: 0) { change(edit.copy(cut = cut.copy(back = it))) }
                    }
                }
                Tool.DRAW -> {
                    val shape = chosen?.takeIf { it.shape != null }
                    Pills { Pen.entries.forEach { Pill(it.label, pen == it) { pen = it; selected = null } } }
                    Dots(shape?.colour ?: colour) { c ->
                        colour = c
                        if (shape != null) { update(shape.id) { it.copy(colour = c) }; keep() }
                    }
                    Slide("Thickness", shape?.line ?: penSize, 0.002f..0.04f, { keep() }) { v ->
                        penSize = v
                        if (shape != null) update(shape.id) { it.copy(line = v) }
                    }
                    val opacity = shape?.alpha ?: penAlpha
                    Slide("Opacity ${(opacity * 100).roundToInt()}", opacity, 0.1f..1f, { keep() }) { v ->
                        penAlpha = v
                        if (shape != null) update(shape.id) { it.copy(alpha = v) }
                    }
                    if (edit.marks.isNotEmpty() || edit.items.any { it.shape != null }) {
                        Pills { Pill("Clear drawings") { change(edit.copy(marks = emptyList(), items = edit.items.filter { it.shape == null })); selected = null } }
                    }
                }
                Tool.TEXT, Tool.STICKER -> {
                    val stickers = tool == Tool.STICKER
                    if (stickers) {
                        for (row in Stickers.chunked(Stickers.size / 2)) {
                            Pills {
                                row.forEach {
                                    Text(it, Modifier.clickable { add(it, true) }.padding(2.dp), style = MaterialTheme.typography.headlineMedium)
                                }
                            }
                        }
                    } else {
                        Pills { Pill("Add text", true, icon = Glyphs.Plus) { typing = 0L } }
                    }
                    if (chosen == null || chosen.shape != null) {
                        Text("Drag to move · corners: remove, turn, resize", color = Grey, style = MaterialTheme.typography.labelSmall)
                    } else {
                        val id = chosen.id
                        Pills {
                            if (!chosen.sticker) Pill("Edit") { typing = id }
                            Pill("Duplicate") {
                                change(edit.copy(items = edit.items + chosen.copy(id = nextId, centre = chosen.centre + Offset(0.04f, 0.04f))))
                                selected = nextId
                                nextId++
                            }
                            Pill("To front") { change(edit.copy(items = edit.items.filter { it.id != id } + chosen)) }
                            Pill("Delete") { change(edit.copy(items = edit.items.filter { it.id != id })); selected = null }
                        }
                        Slide("Size", chosen.size.coerceIn(0.015f, 0.6f), 0.015f..0.6f, { keep() }) { v -> update(id) { it.copy(size = v) } }
                        Slide("Turn ${chosen.angle.roundToInt()}°", chosen.angle.coerceIn(-180f, 180f), -180f..180f, { keep() }) { v -> update(id) { it.copy(angle = v) } }
                        Slide("Opacity ${(chosen.alpha * 100).roundToInt()}", chosen.alpha, 0.1f..1f, { keep() }) { v -> update(id) { it.copy(alpha = v) } }
                        if (!chosen.sticker) {
                            Dots(chosen.colour) { c -> update(id) { it.copy(colour = c) }; keep() }
                            Pills { TextStyle.entries.forEach { style -> Pill(style.label, chosen.style == style) { update(id) { it.copy(style = style) }; keep() } } }
                            Pills { TextFont.entries.forEach { font -> Pill(font.label, chosen.font == font) { update(id) { it.copy(font = font) }; keep() } } }
                        }
                    }
                }
                Tool.FRAME -> {
                    if (picture != null && pixels != null) {
                        Pills {
                            FrameStyle.entries.forEach { style ->
                                Column(Modifier.clickable { change(edit.copy(frame = style)) }, horizontalAlignment = Alignment.CenterHorizontally) {
                                    // Each choice is a small live preview of your own picture in that frame.
                                    val sample = edit.copy(frame = style, frameSize = 0.07f, marks = emptyList(), items = emptyList(), caption = "")
                                    Canvas(
                                        Modifier.size(68.dp).clip(RoundedCornerShape(12.dp)).background(Quiet)
                                            .border(2.dp, if (edit.frame == style) Accent else Color.Transparent, RoundedCornerShape(12.dp)).padding(7.dp),
                                    ) {
                                        val w = sample.crop.width * picture.width
                                        val h = sample.crop.height * picture.height
                                        val space = margins(sample, w, h)
                                        val s = minOf(this.size.width / (w + space.left + space.right), this.size.height / (h + space.top + space.bottom))
                                        drawIntoCanvas {
                                            val canvas = it.nativeCanvas
                                            canvas.save()
                                            canvas.translate(
                                                (this.size.width - (w + space.left + space.right) * s) / 2 + space.left * s,
                                                (this.size.height - (h + space.top + space.bottom) * s) / 2 + space.top * s,
                                            )
                                            canvas.scale(s, s)
                                            drawFramed(canvas, picture, pixels, sample)
                                            canvas.restore()
                                        }
                                    }
                                    Text(style.label, color = if (edit.frame == style) Accent else Color.White, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                    if (edit.frame != FrameStyle.NONE) {
                        Slide("Width ${(edit.frameSize * 100).roundToInt()}", edit.frameSize, 0.01f..0.2f, { keep() }) { edit = edit.copy(frameSize = it) }
                        if (edit.frame != FrameStyle.FILM && edit.frame != FrameStyle.BLUR) Dots(edit.frameColour) { change(edit.copy(frameColour = it)) }
                        if (edit.frame == FrameStyle.POLAROID) Pills { Pill("Write caption", true) { typing = -1L } }
                    }
                }
                Tool.EXPORT -> {
                    source?.let {
                        val sideways = edit.turns % 2 == 1
                        val w = (if (sideways) it.height else it.width) * edit.crop.width
                        val h = (if (sideways) it.width else it.height) * edit.crop.height
                        val space = margins(edit, w, h)
                        val wide = ((w + space.left + space.right) * edit.scale / 100).roundToInt()
                        val tall = ((h + space.top + space.bottom) * edit.scale / 100).roundToInt()
                        Text("Saves as $wide × $tall", color = Color.White)
                    }
                    Pills { listOf("Auto", "JPG", "PNG", "WEBP").forEach { Pill(it, format == it) { format = it } } }
                    Pills { listOf(100, 75, 50, 25).forEach { Pill("$it%", edit.scale == it) { change(edit.copy(scale = it)) } } }
                    Slide("Quality ${quality.roundToInt()}", quality, 40f..100f, {}) { quality = it }
                }
            }
        }
        Row(Modifier.fillMaxWidth().background(Panel).horizontalScroll(rememberScrollState())) {
            Tool.entries.forEach {
                val on = tool == it
                Column(Modifier.width(56.dp).clickable { pick(it) }.padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.clip(CircleShape).background(if (on) Accent else Color.Transparent).padding(horizontal = 9.dp, vertical = 4.dp)) {
                        Icon(it.icon, null, Modifier.size(20.dp), tint = Color.White)
                    }
                    Text(it.label, color = if (on) Color.White else Grey, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                }
            }
        }
    }
    typing?.let { id ->
        var text by remember(id) {
            mutableStateOf(if (id == -1L) edit.caption else edit.items.firstOrNull { it.id == id }?.text.orEmpty())
        }
        AlertDialog(
            onDismissRequest = { typing = null },
            text = { OutlinedTextField(text, { text = it.take(160) }, singleLine = id == -1L, maxLines = 4) },
            confirmButton = {
                com.aveonix.app.ui.IconAct({
                    typing = null
                    if (id == -1L) change(edit.copy(caption = text.trim()))
                    else if (text.isNotBlank()) {
                        if (id == 0L) add(text.trim(), false) else { update(id) { it.copy(text = text.trim()) }; keep() }
                    }
                }, label = "Done")
            },
        )
    }
    fun store() {
        val full = source ?: return
        exporting = false
        saving = true
        failed = false
        cancel.set(false)
        scope.launch {
            var smaller = false
            val journal = OpJournal(File(context.filesDir, "operations"))
            val file = withContext(Dispatchers.IO) { save(full, entry.path, edit, format, quality.roundToInt(), journal) { smaller = true } }
            saving = false
            confirm = false
            if (cancel.get()) file?.delete() else if (file == null) failed = true else {
                PhotoDrafts.delete(context, entry.path)
                if (smaller) android.widget.Toast.makeText(context, "Saved smaller to fit this phone's memory", android.widget.Toast.LENGTH_LONG).show()
                addRecent(context, "photo", file.path)
                MediaScannerConnection.scanFile(context, arrayOf(file.path), null, null)
                onSaved()
            }
        }
    }
    LaunchedEffect(source) {
        if (source != null && startWith.isNotEmpty()) {
            if (startWith == "compress") { format = "JPG"; quality = 70f }
            if (startWith == "compress" || startWith == "export") exporting = true
            Tool.entries.firstOrNull { it.name.equals(startWith, true) }?.let { tool = it }
            startWith = ""
        }
    }
    if (confirm && saving) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text("Stop saving?") },
        confirmButton = { com.aveonix.app.ui.IconAct({ cancel.set(true); confirm = false }, label = "Stop") },
        dismissButton = { com.aveonix.app.ui.IconAct({ confirm = false }, label = "Keep going") },
    )
    if (exporting) AlertDialog(
        onDismissRequest = { exporting = false },
        title = { Text("Save a copy") },
        confirmButton = { com.aveonix.app.ui.IconAct({ store() }, label = "Save") },
        dismissButton = { com.aveonix.app.ui.IconAct({ exporting = false }, label = "Cancel") },
        text = {
            Column {
                Pills { listOf("Auto", "JPG", "PNG", "WEBP").forEach { Pill(it, format == it) { format = it } } }
                Pills { listOf(100, 75, 50, 25).forEach { Pill("$it%", edit.scale == it) { edit = edit.copy(scale = it) } } }
                Text("Quality ${quality.roundToInt()}")
                RulerBar(quality, { quality = it }, valueRange = 40f..100f)
            }
        },
    )
    if (asking) AlertDialog(
        onDismissRequest = { asking = false },
        title = { Text(stringResource(R.string.edit_discard)) },
        confirmButton = { com.aveonix.app.ui.IconAct({ asking = false; PhotoDrafts.delete(context, entry.path); onClose() }, label = stringResource(R.string.edit_discard_yes)) },
        dismissButton = { com.aveonix.app.ui.IconAct({ asking = false }, label = stringResource(R.string.edit_keep)) },
    )
}

private fun halves(item: Item, width: Float, scale: Float, least: Float): Offset {
    val box = extent(item, width)
    return Offset(maxOf(box.width * scale / 2, least), maxOf(box.height * scale / 2, least))
}

/** Where a touched point sits on the photo before it was straightened. */
private fun unstraighten(point: Offset, degrees: Float, width: Float, height: Float): Offset {
    if (degrees == 0f) return point
    val a = Math.toRadians(abs(degrees).toDouble())
    val cover = (Math.cos(a) + maxOf(width / height, height / width) * Math.sin(a)).toFloat()
    val v = turn(Offset((point.x - 0.5f) * width, (point.y - 0.5f) * height), -degrees) / cover
    return Offset(v.x / width + 0.5f, v.y / height + 0.5f)
}

/** [v] turned clockwise by [degrees]. */
private fun turn(v: Offset, degrees: Float): Offset {
    val a = Math.toRadians(degrees.toDouble())
    val c = kotlin.math.cos(a).toFloat()
    val s = kotlin.math.sin(a).toFloat()
    return Offset(v.x * c - v.y * s, v.x * s + v.y * c)
}

@Composable
internal fun Pills(content: @Composable RowScope.() -> Unit) {
    Row(
        Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 3.dp),
        Arrangement.spacedBy(8.dp), Alignment.CenterVertically, content,
    )
}

@Composable
internal fun Pill(label: String, on: Boolean = false, marked: Boolean = false, icon: ImageVector? = null, tap: () -> Unit) {
    val ink = if (marked && !on) Accent else Color.White
    Row(
        Modifier.clip(CircleShape).background(if (on) Accent else Quiet).clickable(onClick = tap).padding(horizontal = 14.dp, vertical = 7.dp),
        Arrangement.spacedBy(6.dp), Alignment.CenterVertically,
    ) {
        val picture = icon ?: pillIcon(label)
        if (picture != null) Icon(picture, null, Modifier.size(16.dp), tint = ink)
        Text(label, color = ink, style = MaterialTheme.typography.labelLarge)
    }
}

/** Every choice gets a picture beside its word, picked from what the word says. */
private fun pillIcon(label: String): ImageVector? {
    val word = label.lowercase()
    fun has(vararg parts: String) = parts.any { it in word }
    return when {
        ':' in word || word == "original" || word == "free" -> Glyphs.Frame
        word.endsWith("×") -> Glyphs.Gauge
        has("exposure", "brightness", "highlight", "shadow", "warm", "light") -> Glyphs.Sun
        has("vignette", "grain", "fade", "enhance", "slow zoom") -> Glyphs.Sparkles
        has("contrast", "saturation", "sharp", "hue", "tint") -> Glyphs.Sliders
        has("text", "word", "font", "caption", "serif", "mono", "bold", "classic", "clear text") -> Glyphs.Type
        has("pen", "neon", "marker", "dashed", "brush", "eraser", "erase") -> Glyphs.Brush
        has("line", "arrow", "box", "oval", "pixel") -> Glyphs.Edit
        has("frame", "bars", "fit", "fill", "reset", "see-through") -> Glyphs.Resize
        has("mute") -> Glyphs.Volume
        has("repeat", "bring back") -> Glyphs.Repeat
        has("start", "playhead", "whole") -> Glyphs.PlayLine
        has("every", "all") -> Glyphs.SelectAll
        else -> Glyphs.Wand
    }
}

@Composable
internal fun Dots(chosen: Int, pick: (Int) -> Unit) {
    Pills {
        listOf(0xFFFFFFFF, 0xFF000000, 0xFFFF453A, 0xFFFF9F0A, 0xFFFFD60A, 0xFF32D74B, 0xFF3B82F6, 0xFFBF5AF2, 0xFFFF375F).forEach {
            val c = it.toInt()
            Box(Modifier.size(30.dp).border(2.dp, if (chosen == c) Accent else Grey, CircleShape).padding(4.dp).clip(CircleShape).background(Color(c)).clickable { pick(c) })
        }
    }
}

@Composable
internal fun Slide(label: String, value: Float, range: ClosedFloatingPointRange<Float>, done: () -> Unit, change: (Float) -> Unit) {
    Row(Modifier.fillMaxWidth().height(34.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.width(96.dp), color = Color.White, style = MaterialTheme.typography.labelMedium)
        RulerBar(value, change, Modifier.weight(1f), range, done, ink = Color.White)
    }
}
