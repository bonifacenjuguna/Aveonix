package com.aveonix.core

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/** The vault password: any characters, 4 to 32 of them. It is never stored. */
object VaultSecret {
    const val MIN = 4
    const val MAX = 32
    private const val ROUNDS = 120_000
    private const val FREE_TRIES = 5

    fun fits(password: String) = password.length in MIN..MAX

    fun salt(): ByteArray = ByteArray(16).also { SecureRandom().nextBytes(it) }

    fun hash(password: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(password.toCharArray(), salt, ROUNDS, 256)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    fun matches(password: String, salt: ByteArray, expected: ByteArray) =
        MessageDigest.isEqual(hash(password, salt), expected)

    /** Seconds to wait after [failures] wrong tries in a row: none, then 30 s doubling up to 15 min. */
    fun waitSeconds(failures: Int): Int =
        if (failures < FREE_TRIES) 0 else minOf(900, 30 shl minOf(failures - FREE_TRIES, 5))
}
