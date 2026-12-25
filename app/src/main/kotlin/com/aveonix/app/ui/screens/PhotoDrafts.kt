package com.aveonix.app.ui.screens

import android.content.Context
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File

/** Keeps an unfinished photo edit, so a call, a crash or a closed app loses nothing. */
internal object PhotoDrafts {
    private const val VERSION = 1

    private fun file(context: Context, path: String) =
        File(File(context.filesDir, "drafts").apply { mkdirs() }, java.util.UUID.nameUUIDFromBytes(path.toByteArray()).toString())

    fun delete(context: Context, path: String) {
        file(context, path).delete()
    }

    @Synchronized
    fun save(context: Context, path: String, edit: PhotoEdit) {
        runCatching {
            val target = file(context, path)
            val part = File(target.path + ".new")
            val source = File(path)
            DataOutputStream(part.outputStream().buffered()).use {
                it.writeInt(VERSION)
                it.writeLong(source.length())
                it.writeLong(source.lastModified())
                it.edit(edit)
            }
            part.renameTo(target)
        }
    }

    /** Null when there is no draft, it is damaged, or the picture has changed since. */
    fun load(context: Context, path: String): PhotoEdit? = runCatching {
        val source = File(path)
        DataInputStream(file(context, path).inputStream().buffered()).use {
            if (it.readInt() != VERSION || it.readLong() != source.length() || it.readLong() != source.lastModified()) null
            else it.edit()
        }
    }.getOrNull()

    private fun <T> DataOutputStream.list(items: Collection<T>, write: DataOutputStream.(T) -> Unit) {
        writeInt(items.size)
        items.forEach { write(it) }
    }

    private fun <T> DataInputStream.list(item: DataInputStream.() -> T): List<T> = List(readInt()) { item() }

    private fun DataOutputStream.point(p: Offset) {
        writeFloat(p.x)
        writeFloat(p.y)
    }

    private fun DataInputStream.point() = Offset(readFloat(), readFloat())

    private fun DataOutputStream.edit(e: PhotoEdit) {
        writeInt(e.turns)
        writeBoolean(e.mirrored)
        writeFloat(e.straighten)
        listOf(e.crop.left, e.crop.top, e.crop.right, e.crop.bottom).forEach { writeFloat(it) }
        list(e.values.entries) { writeUTF(it.key.name); writeFloat(it.value) }
        writeUTF(e.look.name)
        writeFloat(e.strength)
        list(e.marks) { m ->
            writeUTF(m.pen.name)
            list(m.points) { point(it) }
            writeInt(m.colour)
            writeFloat(m.size)
            writeFloat(m.alpha)
        }
        list(e.items) { i ->
            writeLong(i.id)
            writeUTF(i.text)
            point(i.centre)
            writeFloat(i.size)
            writeInt(i.colour)
            writeFloat(i.angle)
            writeUTF(i.style.name)
            writeUTF(i.font.name)
            writeFloat(i.alpha)
            writeBoolean(i.sticker)
            writeUTF(i.shape?.name.orEmpty())
            writeFloat(i.tall)
            writeFloat(i.line)
        }
        writeUTF(e.frame.name)
        writeFloat(e.frameSize)
        writeInt(e.frameColour)
        writeUTF(e.caption)
        writeInt(e.scale)
        val cut = e.cut
        writeBoolean(cut != null)
        if (cut != null) {
            writeBoolean(cut.auto)
            writeFloat(cut.strength)
            list(cut.strokes) { s ->
                writeBoolean(s.restore)
                list(s.points) { point(it) }
                writeFloat(s.size)
            }
            writeBoolean(cut.back != null)
            writeInt(cut.back ?: 0)
        }
    }

    // Arguments are read in the order they are written above.
    private fun DataInputStream.edit() = PhotoEdit(
        turns = readInt(),
        mirrored = readBoolean(),
        straighten = readFloat(),
        crop = Rect(readFloat(), readFloat(), readFloat(), readFloat()),
        values = list { Param.valueOf(readUTF()) to readFloat() }.toMap(),
        look = Look.valueOf(readUTF()),
        strength = readFloat(),
        marks = list { DrawMark(Pen.valueOf(readUTF()), list { point() }, readInt(), readFloat(), readFloat()) },
        items = list {
            Item(
                id = readLong(), text = readUTF(), centre = point(), size = readFloat(), colour = readInt(),
                angle = readFloat(), style = TextStyle.valueOf(readUTF()), font = TextFont.valueOf(readUTF()),
                alpha = readFloat(), sticker = readBoolean(),
                shape = readUTF().takeIf { it.isNotEmpty() }?.let(Pen::valueOf), tall = readFloat(), line = readFloat(),
            )
        },
        frame = FrameStyle.valueOf(readUTF()),
        frameSize = readFloat(),
        frameColour = readInt(),
        caption = readUTF(),
        scale = readInt(),
        cut = if (!readBoolean()) null else Cutout(
            auto = readBoolean(),
            strength = readFloat(),
            strokes = list { CutStroke(readBoolean(), list { point() }, readFloat()) },
            back = readBoolean().let { has -> readInt().takeIf { has } },
        ),
    )
}
