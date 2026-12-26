package com.aveonix.app.ui.screens

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Everything being edited, with undo. A drag is one step: [begin], many [live] calls, then [end]. */
internal class VideoEditorState {
    var project by mutableStateOf(Project())
    var playhead by mutableLongStateOf(0L)
    var playing by mutableStateOf(false)
    var clip by mutableStateOf<Long?>(null)
    var title by mutableStateOf<Long?>(null)
    var track by mutableStateOf<Long?>(null)
    /** The clip whose incoming transition is chosen. */
    var cross by mutableStateOf<Long?>(null)
    var past by mutableStateOf(listOf<Project>())
    var future by mutableStateOf(listOf<Project>())
    private var before: Project? = null

    fun select(clip: Long? = null, title: Long? = null, track: Long? = null, cross: Long? = null) {
        this.clip = clip
        this.title = title
        this.track = track
        this.cross = cross
    }
    fun newId() = (project.clips.map { it.id } + project.titles.map { it.id } + project.tracks.map { it.id }).maxOfOrNull { it + 1 } ?: 1L
    fun begin() { if (before == null) before = project }
    fun end() {
        val old = before ?: return
        before = null
        if (old == project) return
        past = (past + old).takeLast(60)
        future = emptyList()
        playhead = playhead.coerceIn(0, project.duration)
    }
    fun change(next: Project) { begin(); project = next; end() }
    fun live(change: Clip) { val next = keyed(change); project = project.copy(clips = project.clips.map { if (it.id == next.id) next else it }) }
    fun live(change: Title) { val next = keyed(change); project = project.copy(titles = project.titles.map { if (it.id == next.id) next else it }) }
    fun live(next: Track) { project = project.copy(tracks = project.tracks.map { if (it.id == next.id) next else it }) }
    fun change(next: Clip) { begin(); live(next); end() }
    fun change(next: Track) { begin(); live(next); end() }
    fun change(next: Title) { begin(); live(next); end() }
    fun scrub(time: Long) {
        playing = false
        playhead = time.coerceIn(0, project.duration)
    }
    fun undo() {
        val last = past.lastOrNull() ?: return
        future = future + project
        past = past.dropLast(1)
        project = last
        playhead = playhead.coerceIn(0, last.duration)
    }
    fun redo() {
        val next = future.lastOrNull() ?: return
        past = past + project
        future = future.dropLast(1)
        project = next
        playhead = playhead.coerceIn(0, next.duration)
    }
    fun reorder(id: Long, to: Int) {
        val moving = project.clips.firstOrNull { it.id == id } ?: return
        val rest = project.clips - moving
        project = project.copy(clips = rest.toMutableList().apply { add(to.coerceIn(0, rest.size), moving) })
    }
    /** Drops the part of the clip before or after the playhead, leaving at least 200 ms of file. */
    fun cut(before: Boolean) {
        val i = project.indexAt(playhead)
        val c = project.clips.getOrNull(i) ?: return
        val start = project.startOf(i)
        val at = c.from + ((playhead - start) * c.speed).toLong()
        if (at - c.from < 200 || c.to - at < 200) return
        val kept = if (before) c.copy(from = at) else c.copy(to = at)
        change(project.copy(clips = project.clips.map { if (it.id == c.id) kept else it }))
        if (before) scrub(start)
        select(clip = c.id)
    }
    fun shift(id: Long, by: Int) {
        val at = project.clips.indexOfFirst { it.id == id }
        if (at < 0 || at + by !in project.clips.indices) return
        begin()
        reorder(id, at + by)
        end()
    }
    fun split() {
        val i = project.indexAt(playhead)
        val c = project.clips.getOrNull(i) ?: return
        val cut = c.from + ((playhead - project.startOf(i)) * c.speed).toLong()
        if (cut - c.from < 200 || c.to - cut < 200) return
        val second = c.copy(id = newId(), from = cut, cross = Cross.NONE)
        change(project.copy(clips = project.clips.toMutableList().apply { set(i, c.copy(to = cut)); add(i + 1, second) }))
        select(clip = second.id)
    }
}
