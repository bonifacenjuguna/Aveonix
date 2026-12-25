package com.aveonix.app.data

import android.content.Context
import android.util.Base64
import androidx.core.content.edit
import com.aveonix.core.VaultCrypto
import com.aveonix.core.VaultSecret
import java.io.File

sealed interface Unlock {
    class Open(val key: ByteArray) : Unlock
    data object Wrong : Unlock
    class Wait(val seconds: Int) : Unlock
}

/** Lives in private app data, so uninstalling or clearing data removes it. */
class VaultStore(context: Context) {
    private val prefs = context.getSharedPreferences("vault", Context.MODE_PRIVATE)
    val folder = File(context.filesDir, "vault")
    val opened = File(context.cacheDir, "vault_open")

    // "hash" is what 1.31 saved, before there were files to encrypt.
    val exists get() = prefs.contains("key") || prefs.contains("hash")

    /** Slow on purpose: call off the main thread. */
    fun create(password: String): ByteArray = VaultCrypto.newKey().also { save(it, password) }

    /** Slow on purpose: call off the main thread. */
    fun unlock(password: String): Unlock {
        val left = waitLeft()
        if (left > 0) return Unlock.Wait(left)
        val salt = read("salt") ?: return Unlock.Wrong
        val wrapped = read("key")
        val key = if (wrapped != null) {
            VaultCrypto.unwrap(wrapped, password, salt)
        } else {
            read("hash")?.takeIf { VaultSecret.matches(password, salt, it) }?.let { create(password) }
        }
        if (key != null) {
            prefs.edit { remove("failures"); remove("until") }
            return Unlock.Open(key)
        }
        val failures = prefs.getInt("failures", 0) + 1
        val wait = VaultSecret.waitSeconds(failures)
        prefs.edit {
            putInt("failures", failures)
            putLong("until", System.currentTimeMillis() + wait * 1000L)
        }
        return if (wait > 0) Unlock.Wait(wait) else Unlock.Wrong
    }

    fun waitLeft(): Int =
        ((prefs.getLong("until", 0) - System.currentTimeMillis() + 999) / 1000).coerceIn(0, 900).toInt()

    /** Only the small key is encrypted again, so this is quick however full the vault is. */
    fun changePassword(key: ByteArray, password: String) = save(key, password)

    fun reset() {
        folder.deleteRecursively()
        opened.deleteRecursively()
        prefs.edit { clear() }
    }

    private fun save(key: ByteArray, password: String) {
        val salt = VaultSecret.salt()
        val wrapped = VaultCrypto.wrap(key, password, salt)
        // Written to disk before any file depends on this key.
        prefs.edit(commit = true) {
            putString("salt", Base64.encodeToString(salt, Base64.NO_WRAP))
            putString("key", Base64.encodeToString(wrapped, Base64.NO_WRAP))
            remove("hash")
        }
    }

    private fun read(name: String) = prefs.getString(name, null)?.let { Base64.decode(it, Base64.NO_WRAP) }
}
