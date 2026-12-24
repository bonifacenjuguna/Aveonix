package com.aveonix.app.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp
import com.aveonix.core.FileKind

/** Aveonix's own line icons: one stroke weight, no icon library to carry. */
object Glyphs {
    val Home = glyph("home", "M4 11L12 4l8 7M6 10v10h12V10")
    val Browse = glyph("browse", "M3 7h6l2 2h10v10H3z")
    val Tools = glyph("tools", "M4 7h10M18 7h2M4 17h2M10 17h10M16 4v6M8 14v6")
    val Menu = glyph("menu", "M4 7h16M4 12h11M4 17h16")
    val Back = glyph("back", "M15 5l-7 7 7 7")
    val Chevron = glyph("chevron", "M9 5l7 7-7 7")
    val Star = glyph("star", "M12 4l2.400 5 5.600 .700-4.100 3.800 1.100 5.500-5-2.800-5 2.800 1.100-5.500L4 9.700 9.600 9z")
    val Trash = glyph("trash", "M4 7h16M9 7V4h6v3M6 7l1 13h10l1-13")
    val Drive = glyph("drive", "M4 5h16v14H4zM4 14h16M16.500 17h.500")
    val Lock = glyph("lock", "M6 11h12v9H6zM9 11V8a3 3 0 0 1 6 0v3")

    val Plus = glyph("plus", "M12 5v14M5 12h14")
    val Copy = glyph("copy", "M9 9h11v11H9zM5 15H4V4h11v1")
    val Move = glyph("move", "M3 7h6l2 2h10v10H3zM9 14h7M13 11l3 3-3 3")
    val Rename = glyph("rename", "M4 20h4L19 9l-4-4L4 16zM13 7l4 4")
    val Share = glyph("share", "M12 4v11M8 8l4-4 4 4M5 13v7h14v-7")
    val Check = glyph("check", "M5 13l4 4L19 7")
    val Close = glyph("close", "M6 6l12 12M18 6L6 18")
    val SelectAll = glyph("select_all", "M4 4h16v16H4zM8 12l3 3 5-6")

    private val Folder = glyph("folder", "M3 7a2 2 0 0 1 2-2h4l2 2h8a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z")
    private val Image = glyph("image", "M4 5h16v14H4zM4 16l5-5 4 4 3-3 4 4M15 9h.500")
    private val Video = glyph("video", "M4 6h16v12H4zM10 9l5 3-5 3z")
    private val Audio = glyph("audio", "M9 18V6l10-2v12M9 18a2.500 2.500 0 1 1-5 0 2.500 2.500 0 0 1 5 0M19 16a2.500 2.500 0 1 1-5 0 2.500 2.500 0 0 1 5 0")
    private val Document = glyph("document", "M6 3h8l4 4v14H6zM14 3v4h4M9 12h6M9 16h6")
    private val Archive = glyph("archive", "M4 8h16v12H4zM3 4h18v4H3zM10 12h4")
    private val App = glyph("app", "M5 5h6v6H5zM13 5h6v6h-6zM5 13h6v6H5zM16 13v6M13 16h6")
    private val Other = glyph("other", "M6 3h8l4 4v14H6zM14 3v4h4")

    fun of(kind: FileKind): ImageVector = when (kind) {
        FileKind.FOLDER -> Folder
        FileKind.IMAGE -> Image
        FileKind.VIDEO -> Video
        FileKind.AUDIO -> Audio
        FileKind.DOCUMENT -> Document
        FileKind.ARCHIVE -> Archive
        FileKind.APP -> App
        FileKind.OTHER -> Other
    }

    private fun glyph(name: String, path: String): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).addPath(
            pathData = addPathNodes(path),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ).build()
}
