package app.avefiles

import app.avefiles.R
import app.avefiles.Words
import app.avefiles.data.Unlock

import android.app.Application
import android.graphics.Bitmap
import android.os.Environment
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.avefiles.data.VaultStore
import app.avefiles.ui.screens.decode
import app.avefiles.core.FileKind
import app.avefiles.core.FileKinds
import app.avefiles.core.VaultBox
import app.avefiles.core.VaultCancelled
import app.avefiles.core.VaultFull
import app.avefiles.core.VaultItem
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class VaultJob(val title: String, val name: String, val index: Int, val count: Int, val fraction: Float)

/** [done] moved, [failed] stayed where they were, [kept] are inside but the original remains. */
private class Outcome(var done: Int = 0, var failed: Int = 0, var kept: Int = 0, var full: Boolean = false) {
    val touched = mutableListOf<String>()
}

/**
 * The open vault. The key is held only while the vault is on screen or a move is
 * still running; locking never interrupts a move half way through a file.
 */
class VaultController(
    app: Application,
    private val scope: CoroutineScope,
    private val finished: (message: String, touched: List<String>) -> Unit,
) {
    val store = VaultStore(app)
    private val thumbs = File(app.cacheDir, "thumbs")
    private var box by mutableStateOf<VaultBox?>(null)
    private var key: ByteArray? = null
    private val cancel = AtomicBoolean(false)

    var items by mutableStateOf(emptyList<VaultItem>())
        private set
    var waiting by mutableStateOf(emptyList<String>())
        private set
    var job by mutableStateOf<VaultJob?>(null)
        private set
    var damaged by mutableStateOf(false)
        private set
    val isOpen get() = box != null

    init {
        // A viewed copy must not outlive the process that made it.
        store.opened.deleteRecursively()
    }

    fun queue(paths: List<String>) {
        waiting = (waiting + paths).distinct()
        importWaiting()
    }

    fun unlocked(newKey: ByteArray) {
        val opened = VaultBox(store.folder, newKey)
        key = newKey
        box = opened
        damaged = false
        scope.launch {
            if (job == null) withContext(Dispatchers.IO) { opened.tidy() }
            reload()
            importWaiting()
        }
    }

    fun lock() {
        box = null
        key = null
        items = emptyList()
        waiting = emptyList()
        store.opened.deleteRecursively()
    }

    fun changePassword(current: String, new: String, done: (Boolean) -> Unit) {
        val held = key ?: return
        scope.launch {
            val right = withContext(Dispatchers.Default) {
                (store.unlock(current) is Unlock.Open).also { if (it) store.changePassword(held, new) }
            }
            done(right)
        }
    }

    fun cancelJob() = cancel.set(true)

    suspend fun reload() {
        val open = box ?: return
        val read = withContext(Dispatchers.IO) { runCatching { open.items() } }
        if (box !== open) return
        damaged = read.isFailure
        items = read.getOrDefault(emptyList())
    }

    suspend fun thumbnail(item: VaultItem): ByteArray? {
        val open = box ?: return null
        return withContext(Dispatchers.IO) { open.thumbnail(item) }
    }

    /** A readable copy in private cache, for the viewer. */
    suspend fun openCopy(item: VaultItem, isCancelled: () -> Boolean): File? {
        val open = box ?: return null
        return withContext(Dispatchers.IO) {
            val target = File(File(store.opened, item.id), item.name)
            try {
                target.parentFile?.mkdirs()
                open.decryptTo(item, target, { isCancelled() || box !== open })
                target
            } catch (_: IOException) {
                null
            } catch (_: VaultCancelled) {
                null
            }
        }
    }

    fun closeCopy(item: VaultItem) {
        File(store.opened, item.id).deleteRecursively()
    }

    fun rename(item: VaultItem, name: String, done: (Boolean) -> Unit) {
        val open = box ?: return
        scope.launch {
            val ok = withContext(Dispatchers.IO) { runCatching { open.rename(item.id, name.trim()) }.getOrDefault(false) }
            reload()
            done(ok)
        }
    }

    fun delete(chosen: List<VaultItem>, gone: () -> Unit = {}) {
        val open = box ?: return
        scope.launch {
            val ok = withContext(Dispatchers.IO) { runCatching { open.delete(chosen.map { it.id }.toSet()) }.isSuccess }
            reload()
            if (ok) gone()
            finished(if (ok) Words.of(R.string.z_gone, count(chosen.size)) else Words.of(R.string.m_88_could_not_delete), emptyList())
        }
    }

    fun moveOut(chosen: List<VaultItem>) {
        val open = box ?: return
        if (job != null) return
        cancel.set(false)
        job = VaultJob(Words.of(R.string.m_89_moving_out), "", 1, chosen.size, 0f)
        scope.launch {
            val outcome = withContext(Dispatchers.IO) {
                val result = Outcome()
                val meter = Meter(Words.of(R.string.m_89_moving_out), chosen.size, chosen.sumOf { it.size })
                for ((i, item) in chosen.withIndex()) {
                    if (cancel.get()) break
                    meter.start(i, item.name)
                    try {
                        result.touched += giveBack(open, item, meter).path
                        result.done++
                    } catch (_: VaultCancelled) {
                        break
                    } catch (_: VaultFull) {
                        result.full = true
                        result.failed++
                    } catch (_: IOException) {
                        result.failed++
                    } catch (_: SecurityException) {
                        result.failed++
                    }
                }
                result
            }
            job = null
            reload()
            finished(describe(Words.of(R.string.z_out), outcome), outcome.touched)
            importWaiting()
        }
    }

    /** Back to where it came from; to Download if that place no longer accepts it. */
    private fun giveBack(open: VaultBox, item: VaultItem, meter: Meter): File {
        val download = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        val home = File(item.from).takeIf { item.from.startsWith("/storage/") } ?: download
        return try {
            open.moveOut(item, home, cancel::get, meter::add)
        } catch (e: VaultFull) {
            throw e
        } catch (e: IOException) {
            if (home == download) throw e
            open.moveOut(item, download, cancel::get, meter::add)
        }
    }

    private fun importWaiting() {
        val open = box ?: return
        if (job != null || waiting.isEmpty()) return
        val paths = waiting
        waiting = emptyList()
        cancel.set(false)
        job = VaultJob(Words.of(R.string.m_90_moving_into_vault), "", 1, paths.size, 0f)
        scope.launch {
            val outcome = withContext(Dispatchers.IO) { bringIn(open, paths) }
            job = null
            reload()
            finished(describe(Words.of(R.string.z_in), outcome), outcome.touched)
            importWaiting()
        }
    }

    private fun bringIn(open: VaultBox, paths: List<String>): Outcome {
        val result = Outcome()
        val files = paths.flatMap { path ->
            File(path).walkTopDown()
                .onEnter { !Files.isSymbolicLink(it.toPath()) }
                .filter { it.isFile && !Files.isSymbolicLink(it.toPath()) }
                .toList()
        }.distinct()
        val meter = Meter(Words.of(R.string.m_90_moving_into_vault), files.size, files.sumOf { it.length() })
        for ((i, file) in files.withIndex()) {
            if (cancel.get()) break
            meter.start(i, file.name)
            try {
                val removed = open.add(file, thumbnail(file), cancel::get, meter::add)
                result.done++
                if (removed) result.touched += file.path else result.kept++
            } catch (_: VaultCancelled) {
                break
            } catch (_: VaultFull) {
                result.full = true
                result.failed++
            } catch (_: IOException) {
                result.failed++
            } catch (_: SecurityException) {
                result.failed++
            }
        }
        // Folders that are empty now go too; anything with a file left in it stays.
        paths.map(::File).filter { it.isDirectory }.forEach { folder ->
            folder.walkBottomUp().filter { it.isDirectory }.forEach { it.delete() }
        }
        // The app's own picture cache would otherwise keep readable previews of hidden files.
        if (result.done > 0) thumbs.deleteRecursively()
        return result
    }

    private fun thumbnail(file: File): ByteArray? {
        val kind = FileKinds.of(file.name)
        if (kind != FileKind.IMAGE && kind != FileKind.VIDEO && kind != FileKind.AUDIO) return null
        val picture = decode(file.path, kind, 720) ?: return null
        val scale = minOf(1f, 1440f / maxOf(picture.width, picture.height))
        val small = Bitmap.createScaledBitmap(
            picture, (picture.width * scale).toInt().coerceAtLeast(1), (picture.height * scale).toInt().coerceAtLeast(1), true,
        )
        return ByteArrayOutputStream().also { small.compress(Bitmap.CompressFormat.JPEG, 92, it) }.toByteArray()
    }

    private inner class Meter(private val title: String, private val count: Int, private val total: Long) {
        private var moved = 0L
        private var percent = -1
        private var index = 1
        private var name = ""

        fun start(i: Int, file: String) {
            index = i + 1
            name = file
            percent = -1
            add(0)
        }

        fun add(bytes: Int) {
            moved += bytes
            val now = if (total > 0) (moved * 100 / total).toInt().coerceAtMost(100) else 0
            if (now != percent) {
                percent = now
                job = VaultJob(title, name, index, count, now / 100f)
            }
        }
    }

    private fun count(n: Int) = Words.count(R.plurals.file_count, n)

    private fun describe(verb: String, o: Outcome): String = buildString {
        append(if (o.done == 0 && o.failed == 0) Words.of(R.string.m_91_nothing_was, verb) else "${count(o.done)} $verb")
        if (o.failed > 0) append(if (o.full) Words.of(R.string.z_space, count(o.failed)) else Words.of(R.string.z_nomove, count(o.failed)))
        if (o.kept > 0) append(Words.of(R.string.z_kept, count(o.kept)))
        if (cancel.get()) append(Words.of(R.string.z_stopped))
    }
}
