package com.aveonix.core

object BatchRename {
    /** "Trip" gives "Trip 1.jpg", "Trip 2.png" and so on, keeping each extension. */
    fun names(old: List<String>, base: String): List<String> = old.mapIndexed { i, name ->
        val dot = name.lastIndexOf('.')
        "${base.trim()} ${i + 1}" + if (dot > 0) name.substring(dot) else ""
    }
}
