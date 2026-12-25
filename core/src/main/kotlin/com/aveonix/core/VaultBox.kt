package com.aveonix.core

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.OutputStream
import java.security.MessageDigest
import java.util.UUID

/** One file kept in the vault. [from] is the folder it came out of. */
data class VaultItem(val id: String, val name: String, val from: String, val size: Long, val added: Long, val modified: Long) {
    val kind: FileKind get() = FileKinds.of(name)
}

/**
 * The files of one vault. Names, places and contents are all encrypted on disk.
 * Rule: an original is removed only after its copy has been read back and matches.
 * Blocking calls.
 */
class VaultBox(private val folder: File, private val key: ByteArray) {

    fun items(): List<VaultItem> = synchronized(LOCK) { load() }

    /** Removes half-written files left by a stopped move. Call only when nothing is running. */
    fun tidy() {
        folder.listFiles()?.filter { it.name.endsWith(".part") }?.forEach { it.delete() }
    }

    /**
     * Moves [source] in. Returns false when the copy is safe inside but the original
     * could not be removed. Throws when nothing was moved; the original is then untouched.
     */
    fun add(source: File, thumbnail: ByteArray?, isCancelled: () -> Boolean = { false }, onBytes: (Int) -> Unit = {}): Boolean {
        if (!folder.isDirectory && !folder.mkdirs()) throw IOException("Cannot create the vault")
        if (folder.usableSpace < source.length() + MARGIN) throw VaultFull()
        val id = UUID.randomUUID().toString()
        val part = File(folder, "$id.part")
        val kept = File(folder, id)
        val small = File(folder, "$id.t")
        val length = source.length()
        val modified = source.lastModified()
        var done = false
        try {
            val read = MessageDigest.getInstance("SHA-256")
            var count = 0L
            source.inputStream().use { input ->
                FileOutputStream(part).use { output ->
                    VaultCrypto.encrypt(input, output, key) { bytes, n ->
                        if (isCancelled()) throw VaultCancelled()
                        read.update(bytes, 0, n)
                        count += n
                        onBytes(n)
                    }
                    output.fd.sync()
                }
            }
            val back = MessageDigest.getInstance("SHA-256")
            part.inputStream().buffered().use { input ->
                VaultCrypto.decrypt(input, Nowhere, key) { bytes, n ->
                    if (isCancelled()) throw VaultCancelled()
                    back.update(bytes, 0, n)
                }
            }
            val same = MessageDigest.isEqual(read.digest(), back.digest())
            if (!same || count != length || source.length() != length || source.lastModified() != modified) {
                throw IOException("The file changed while moving")
            }
            if (!part.renameTo(kept)) throw IOException("Cannot keep the file")
            thumbnail?.let { small.writeBytes(VaultCrypto.seal(it, key)) }
            synchronized(LOCK) {
                save(load() + VaultItem(id, source.name, source.parent.orEmpty(), length, System.currentTimeMillis(), modified))
            }
            done = true
        } finally {
            if (!done) {
                part.delete()
                kept.delete()
                small.delete()
            }
        }
        return source.delete()
    }

    fun thumbnail(item: VaultItem): ByteArray? {
        val file = File(folder, "${item.id}.t")
        return if (file.isFile) runCatching { VaultCrypto.open(file.readBytes(), key) }.getOrNull() else null
    }

    /** Writes a readable copy to [target]. Nothing is left behind if it fails. */
    fun decryptTo(item: VaultItem, target: File, isCancelled: () -> Boolean = { false }, onBytes: (Int) -> Unit = {}) {
        var done = false
        try {
            File(folder, item.id).inputStream().buffered().use { input ->
                FileOutputStream(target).use { output ->
                    VaultCrypto.decrypt(input, output, key) { _, n ->
                        if (isCancelled()) throw VaultCancelled()
                        onBytes(n)
                    }
                    output.fd.sync()
                }
            }
            done = true
        } finally {
            if (!done) target.delete()
        }
    }

    /** Moves an item out into [destination] without overwriting anything, and returns the new file. */
    fun moveOut(item: VaultItem, destination: File, isCancelled: () -> Boolean = { false }, onBytes: (Int) -> Unit = {}): File {
        if (!destination.isDirectory && !destination.mkdirs()) throw IOException("Cannot use that folder")
        if (destination.usableSpace < item.size + MARGIN) throw VaultFull()
        val spare = FileNames.free(destination, ".aveonix-part", isFolder = true)
        decryptTo(item, spare, isCancelled, onBytes)
        val target = FileNames.free(destination, item.name, isFolder = false)
        if (!spare.renameTo(target)) {
            spare.delete()
            throw IOException("Cannot name the file")
        }
        target.setLastModified(item.modified)
        delete(setOf(item.id))
        return target
    }

    fun delete(ids: Set<String>) {
        synchronized(LOCK) { save(load().filterNot { it.id in ids }) }
        ids.forEach {
            File(folder, it).delete()
            File(folder, "$it.t").delete()
        }
    }

    fun rename(id: String, name: String): Boolean {
        if (FileNames.problem(name) != null) return false
        synchronized(LOCK) { save(load().map { if (it.id == id) it.copy(name = name) else it }) }
        return true
    }

    /** A damaged list throws; it is never replaced with an empty one. */
    private fun load(): List<VaultItem> {
        val file = File(folder, INDEX)
        if (!file.exists()) return emptyList()
        val data = DataInputStream(ByteArrayInputStream(VaultCrypto.open(file.readBytes(), key)))
        return List(data.readInt()) {
            VaultItem(data.readUTF(), data.readUTF(), data.readUTF(), data.readLong(), data.readLong(), data.readLong())
        }
    }

    private fun save(items: List<VaultItem>) {
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).use { data ->
            data.writeInt(items.size)
            items.forEach {
                data.writeUTF(it.id)
                data.writeUTF(it.name)
                data.writeUTF(it.from)
                data.writeLong(it.size)
                data.writeLong(it.added)
                data.writeLong(it.modified)
            }
        }
        val spare = File(folder, "$INDEX.tmp")
        FileOutputStream(spare).use {
            it.write(VaultCrypto.seal(bytes.toByteArray(), key))
            it.fd.sync()
        }
        if (!spare.renameTo(File(folder, INDEX))) throw IOException("Cannot save the vault list")
    }

    private object Nowhere : OutputStream() {
        override fun write(b: Int) = Unit
        override fun write(b: ByteArray, off: Int, len: Int) = Unit
    }

    private companion object {
        const val INDEX = "index"
        const val MARGIN = 8L * 1024 * 1024
        val LOCK = Any()
    }
}

class VaultFull : IOException("Not enough space")

class VaultCancelled : RuntimeException()
