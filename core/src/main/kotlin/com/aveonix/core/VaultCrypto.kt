package com.aveonix.core

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.security.GeneralSecurityException
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * AES-256-GCM in 64 KB pieces, so large files never sit in memory. Every piece is
 * authenticated, and the last one is marked, so a changed or cut file is refused.
 */
object VaultCrypto {
    private const val PIECE = 64 * 1024
    private const val TAG = 16
    private const val MAGIC = 0x41565831 // "AVX1"
    private val random = SecureRandom()

    fun newKey(): ByteArray = ByteArray(32).also { random.nextBytes(it) }

    /** Locks the vault's key with the password, so changing the password re-encrypts no files. */
    fun wrap(key: ByteArray, password: String, salt: ByteArray): ByteArray =
        seal(key, VaultSecret.hash(password, salt))

    /** Null when the password is wrong. */
    fun unwrap(wrapped: ByteArray, password: String, salt: ByteArray): ByteArray? = try {
        open(wrapped, VaultSecret.hash(password, salt))
    } catch (_: IOException) {
        null
    }

    fun seal(plain: ByteArray, key: ByteArray): ByteArray =
        ByteArrayOutputStream().also { encrypt(ByteArrayInputStream(plain), it, key) }.toByteArray()

    fun open(sealed: ByteArray, key: ByteArray): ByteArray =
        ByteArrayOutputStream().also { decrypt(ByteArrayInputStream(sealed), it, key) }.toByteArray()

    fun encrypt(input: InputStream, output: OutputStream, key: ByteArray, onPlain: (ByteArray, Int) -> Unit = { _, _ -> }) {
        val out = DataOutputStream(output)
        val prefix = ByteArray(8).also { random.nextBytes(it) }
        out.writeInt(MAGIC)
        out.write(prefix)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        val secret = SecretKeySpec(key, "AES")
        var current = ByteArray(PIECE)
        var next = ByteArray(PIECE)
        var length = fill(input, current)
        var number = 0
        while (true) {
            val following = if (length == PIECE) fill(input, next) else 0
            val last = following == 0
            onPlain(current, length)
            cipher.init(Cipher.ENCRYPT_MODE, secret, GCMParameterSpec(TAG * 8, nonce(prefix, number++)))
            cipher.updateAAD(byteArrayOf(if (last) 1 else 0))
            val sealed = cipher.doFinal(current, 0, length)
            out.writeBoolean(last)
            out.writeInt(sealed.size)
            out.write(sealed)
            if (last) break
            current = next.also { next = current }
            length = following
        }
        out.flush()
    }

    fun decrypt(input: InputStream, output: OutputStream, key: ByteArray, onPlain: (ByteArray, Int) -> Unit = { _, _ -> }) {
        val source = DataInputStream(input)
        if (source.readInt() != MAGIC) throw IOException("Not a vault file")
        val prefix = ByteArray(8).also { source.readFully(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        val secret = SecretKeySpec(key, "AES")
        var number = 0
        while (true) {
            val last = source.readBoolean()
            val size = source.readInt()
            if (size < TAG || size > PIECE + TAG) throw IOException("Damaged vault file")
            val sealed = ByteArray(size).also { source.readFully(it) }
            val plain = try {
                cipher.init(Cipher.DECRYPT_MODE, secret, GCMParameterSpec(TAG * 8, nonce(prefix, number++)))
                cipher.updateAAD(byteArrayOf(if (last) 1 else 0))
                cipher.doFinal(sealed)
            } catch (e: GeneralSecurityException) {
                throw IOException("Damaged file or wrong key", e)
            }
            onPlain(plain, plain.size)
            output.write(plain)
            if (last) break
        }
        output.flush()
    }

    private fun nonce(prefix: ByteArray, number: Int) = ByteArray(12).also {
        prefix.copyInto(it)
        for (i in 0..3) it[8 + i] = (number ushr (24 - 8 * i)).toByte()
    }

    private fun fill(input: InputStream, into: ByteArray): Int {
        var total = 0
        while (total < into.size) {
            val read = input.read(into, total, into.size - total)
            if (read < 0) break
            total += read
        }
        return total
    }
}
