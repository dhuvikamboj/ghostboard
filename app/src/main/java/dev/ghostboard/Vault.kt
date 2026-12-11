package dev.ghostboard

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Learned words at rest: AES-256-GCM with a key that lives in the Android Keystore and never leaves it.
 * Panic wipe deletes the key, so any copy of the files is unreadable (crypto-shredding).
 */
object Vault {
    private const val ALIAS = "ghostboard-vault"
    private val MAGIC = "GBV1".toByteArray()

    private fun ks() = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }

    private fun key(): SecretKey = (ks().getKey(ALIAS, null) as? SecretKey) ?: KeyGenerator
        .getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        .apply {
            init(KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build())
        }.generateKey()

    fun write(f: File, text: String) {
        val c = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key()) }
        val tmp = File(f.path + ".tmp")
        tmp.writeBytes(MAGIC + c.iv + c.doFinal(text.toByteArray()))
        tmp.renameTo(f)
    }

    /** Reads an encrypted file, or a plain one from before encryption existed (rewritten encrypted on next save). */
    fun read(f: File): String {
        if (!f.exists()) return ""
        val b = f.readBytes()
        if (b.size < MAGIC.size + 12 || !b.copyOfRange(0, MAGIC.size).contentEquals(MAGIC)) return String(b)
        val iv = b.copyOfRange(MAGIC.size, MAGIC.size + 12)
        val c = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, iv)) }
        return String(c.doFinal(b, MAGIC.size + 12, b.size - MAGIC.size - 12))
    }

    fun shred() = runCatching { ks().deleteEntry(ALIAS) }
}
