package dev.ghostboard

import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Secret messages: AES-256-GCM with a key stretched from a passphrase (PBKDF2-SHA256), as plain text that
 * survives any chat app. Format: "🔒ghost:" + base64(version | salt | iv | ciphertext+tag). Pure, unit-tested.
 */
object Seal {
    private const val PREFIX = "🔒ghost:"
    private const val V: Byte = 1
    private const val ITER = 120_000
    private val FIND = Regex("ghost:([A-Za-z0-9+/]{40,}=*)")
    private val rnd = SecureRandom()

    private fun key(pass: String, salt: ByteArray) = SecretKeySpec(
        SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            .generateSecret(PBEKeySpec(pass.toCharArray(), salt, ITER, 256)).encoded, "AES",
    )

    fun seal(text: String, pass: String): String {
        val salt = ByteArray(16).also(rnd::nextBytes)
        val iv = ByteArray(12).also(rnd::nextBytes)
        val c = Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(Cipher.ENCRYPT_MODE, key(pass, salt), GCMParameterSpec(128, iv)); updateAAD(byteArrayOf(V))
        }
        return PREFIX + Base64.getEncoder().encodeToString(byteArrayOf(V) + salt + iv + c.doFinal(text.toByteArray()))
    }

    /** The sealed part of [text] (a chat message may wrap it in other words), or null. */
    fun find(text: String): String? = FIND.find(text)?.groupValues?.get(1)

    /** The message, or null for a wrong passphrase or a changed message. */
    fun open(box: String, pass: String): String? = runCatching {
        val b = Base64.getDecoder().decode(box)
        require(b[0] == V)
        val c = Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(Cipher.DECRYPT_MODE, key(pass, b.copyOfRange(1, 17)), GCMParameterSpec(128, b.copyOfRange(17, 29)))
            updateAAD(byteArrayOf(V))
        }
        String(c.doFinal(b, 29, b.size - 29))
    }.getOrNull()

    // No 0/O, 1/l/I: someone may have to read it off a screen.
    private const val LOWER = "abcdefghijkmnopqrstuvwxyz"
    private const val UPPER = "ABCDEFGHJKLMNPQRSTUVWXYZ"
    private const val DIGITS = "23456789"
    private const val SYMBOLS = "!@#$%^&*-_=+?"

    /** A random password with at least one of each kind of character. */
    fun password(n: Int = 20): String {
        val all = LOWER + UPPER + DIGITS + SYMBOLS
        while (true) {
            val p = String(CharArray(n) { all[rnd.nextInt(all.length)] })
            if (listOf(LOWER, UPPER, DIGITS, SYMBOLS).all { set -> p.any { it in set } }) return p
        }
    }
}
