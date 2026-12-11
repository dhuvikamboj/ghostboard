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
 * survives any chat app. Format: "🔒ghost:" + base64(version | salt | iv | ciphertext+tag); version 2 adds an
 * 8-byte expiry (epoch seconds) after the version, authenticated with it. Pure, unit-tested.
 * ponytail: the expiry is enforced by Ghostboard when opening, not by the maths: anyone with the passphrase and
 * their own decoder could still read an expired message.
 */
object Seal {
    private const val PREFIX = "🔒ghost:"
    private const val V: Byte = 1
    private const val V2: Byte = 2
    private const val ITER = 120_000
    private val FIND = Regex("ghost:([A-Za-z0-9+/]{40,}=*)")
    private val rnd = SecureRandom()

    private fun key(pass: String, salt: ByteArray) = SecretKeySpec(
        SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            .generateSecret(PBEKeySpec(pass.toCharArray(), salt, ITER, 256)).encoded, "AES",
    )

    /** [expires]: epoch seconds after which Ghostboard won't open it, or 0 for never. */
    fun seal(text: String, pass: String, expires: Long = 0): String {
        val head = if (expires > 0) byteArrayOf(V2) + java.nio.ByteBuffer.allocate(8).putLong(expires).array() else byteArrayOf(V)
        val salt = ByteArray(16).also(rnd::nextBytes)
        val iv = ByteArray(12).also(rnd::nextBytes)
        val c = Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(Cipher.ENCRYPT_MODE, key(pass, salt), GCMParameterSpec(128, iv)); updateAAD(head)
        }
        return PREFIX + Base64.getEncoder().encodeToString(head + salt + iv + c.doFinal(text.toByteArray()))
    }

    /** When [box] expires (epoch seconds), or 0 if never. */
    fun expiry(box: String): Long = runCatching {
        val b = Base64.getDecoder().decode(box)
        if (b[0] == V2) java.nio.ByteBuffer.wrap(b, 1, 8).long else 0L
    }.getOrDefault(0L)

    /** The sealed part of [text] (a chat message may wrap it in other words), or null. */
    fun find(text: String): String? = FIND.find(text)?.groupValues?.get(1)

    /** The message, or null for a wrong passphrase, a changed message, or one past its expiry at [now] (epoch s). */
    fun open(box: String, pass: String, now: Long = System.currentTimeMillis() / 1000): String? = runCatching {
        val b = Base64.getDecoder().decode(box)
        val h = when (b[0]) { V -> 1; V2 -> 9; else -> error("version") }
        val exp = expiry(box)
        require(exp == 0L || now < exp)
        val c = Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(Cipher.DECRYPT_MODE, key(pass, b.copyOfRange(h, h + 16)), GCMParameterSpec(128, b.copyOfRange(h + 16, h + 28)))
            updateAAD(b.copyOfRange(0, h))
        }
        String(c.doFinal(b, h + 28, b.size - h - 28))
    }.getOrNull()

    // No 0/O, 1/l/I: someone may have to read it off a screen.
    private const val LOWER = "abcdefghijkmnopqrstuvwxyz"
    private const val UPPER = "ABCDEFGHJKLMNPQRSTUVWXYZ"
    private const val DIGITS = "23456789"
    private const val SYMBOLS = "!@#$%^&*-_=+?"

    /** [n] random words from [words], joined by dashes: about log2(words.size) bits each. */
    fun passphrase(words: List<String>, n: Int = 5): String = List(n) { words[rnd.nextInt(words.size)] }.joinToString("-")

    /** A random password with at least one of each kind of character. */
    fun password(n: Int = 20): String {
        val all = LOWER + UPPER + DIGITS + SYMBOLS
        while (true) {
            val p = String(CharArray(n) { all[rnd.nextInt(all.length)] })
            if (listOf(LOWER, UPPER, DIGITS, SYMBOLS).all { set -> p.any { it in set } }) return p
        }
    }
}
