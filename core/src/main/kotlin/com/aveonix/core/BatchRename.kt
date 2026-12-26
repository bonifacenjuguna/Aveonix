package com.aveonix.core

import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class LetterCase { KEEP, LOWER, UPPER, TITLE }
enum class Place { OFF, BEFORE, AFTER }
enum class RenameState { READY, SAME, INVALID, TAKEN }

data class RenameRule(
    val base: String = "",
    val find: String = "",
    val replace: String = "",
    val matchCase: Boolean = false,
    val case: LetterCase = LetterCase.KEEP,
    val date: Place = Place.OFF,
    val datePattern: String = "yyyy-MM-dd",
    val number: Place = Place.OFF,
    val start: Int = 1,
    val digits: Int = 1,
)

data class Renaming(val from: File, val to: File, val state: RenameState)

object BatchRename {
    /** Name, then find and replace, letter case, date and number. Extensions are never touched. */
    fun name(old: String, isFolder: Boolean, modified: Long, index: Int, rule: RenameRule): String {
        val cut = FileNames.stemLength(old, isFolder)
        var stem = rule.base.trim().ifEmpty { old.substring(0, cut) }
        if (rule.find.isNotEmpty()) stem = stem.replace(rule.find, rule.replace, ignoreCase = !rule.matchCase)
        stem = when (rule.case) {
            LetterCase.KEEP -> stem
            LetterCase.LOWER -> stem.lowercase()
            LetterCase.UPPER -> stem.uppercase()
            LetterCase.TITLE -> stem.split(' ').joinToString(" ") { word -> word.lowercase().replaceFirstChar { it.uppercase() } }
        }
        fun add(part: String, place: Place) {
            stem = when {
                place == Place.OFF -> stem
                stem.isEmpty() -> part
                place == Place.BEFORE -> "$part $stem"
                else -> "$stem $part"
            }
        }
        if (rule.date != Place.OFF) add(SimpleDateFormat(rule.datePattern, Locale.US).format(Date(modified)), rule.date)
        add((rule.start + index).toString().padStart(rule.digits, '0'), rule.number)
        val extension = old.substring(cut)
        return if (stem.isBlank()) "" else stem + extension
    }

    /** What would happen, without touching anything. Names are compared ignoring case, as shared storage does. */
    fun plan(files: List<File>, rule: RenameRule): List<Renaming> {
        val names = files.mapIndexed { i, f -> name(f.name, f.isDirectory, f.lastModified(), i, rule) }
        fun key(f: File) = f.path.lowercase()
        val targets = files.mapIndexed { i, f -> File(f.parentFile, names[i]) }
        val wanted = targets.groupingBy(::key).eachCount()
        val states = files.mapIndexed { i, f ->
            when {
                FileNames.problem(names[i]) != null -> RenameState.INVALID
                names[i] == f.name -> RenameState.SAME
                wanted.getValue(key(targets[i])) > 1 -> RenameState.TAKEN
                else -> RenameState.READY
            }
        }.toMutableList()
        // A name is free only if nothing holds it, or its holder is itself moving away.
        do {
            var changed = false
            val leaving = files.indices.filter { states[it] == RenameState.READY }.map { key(files[it]) }.toSet()
            for (i in files.indices) {
                if (states[i] == RenameState.READY && targets[i].exists() && key(targets[i]) !in leaving) {
                    states[i] = RenameState.TAKEN
                    changed = true
                }
            }
        } while (changed)
        return files.indices.map { Renaming(files[it], targets[it], states[it]) }
    }

    /**
     * Renames in two passes through spare names, so files can swap or shift numbers.
     * Returns the pairs that really moved. Nothing is ever overwritten.
     */
    fun apply(moves: List<Pair<File, File>>): List<Pair<File, File>> {
        val parked = moves.mapNotNull { (from, to) ->
            val spare = FileNames.free(from.parentFile ?: return@mapNotNull null, ".aveonix-rename-${from.name.take(60)}", isFolder = true)
            if (from.renameTo(spare)) Triple(from, spare, to) else null
        }
        val stuck = mutableListOf<Pair<File, File>>()
        val done = parked.mapNotNull { (from, spare, to) ->
            if (!to.exists() && spare.renameTo(to)) from to to else null.also { stuck += spare to from }
        }
        // Whatever could not arrive goes back, under a free name if its old one was just taken.
        stuck.forEach { (spare, from) -> spare.renameTo(FileNames.free(from.parentFile!!, from.name, spare.isDirectory)) }
        return done
    }
}
