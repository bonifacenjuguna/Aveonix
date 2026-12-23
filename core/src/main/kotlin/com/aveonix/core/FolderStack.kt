package com.aveonix.core

/**
 * The open folders, deepest last. Each level remembers where on screen it was
 * opened from, so it can fold back into the same spot.
 */
data class FolderStack(val levels: List<Level>) {
    data class Level(val path: String, val originX: Float = 0.5f, val originY: Float = 0.5f)

    init {
        require(levels.isNotEmpty()) { "A stack always has its root" }
    }

    val current: Level get() = levels.last()
    val depth: Int get() = levels.size
    val canGoUp: Boolean get() = levels.size > 1

    fun open(path: String, originX: Float = 0.5f, originY: Float = 0.5f): FolderStack =
        if (path == current.path) this
        else FolderStack(levels + Level(path, originX.coerceIn(0f, 1f), originY.coerceIn(0f, 1f)))

    fun up(): FolderStack = if (canGoUp) FolderStack(levels.dropLast(1)) else this

    /** Jump back to a breadcrumb. */
    fun jumpTo(index: Int): FolderStack =
        if (index in levels.indices) FolderStack(levels.take(index + 1)) else this

    companion object {
        fun at(root: String) = FolderStack(listOf(Level(root)))
    }
}
