package com.musenger.app.data

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** AES-GCM for the local store, with a key that never leaves the Android Keystore. */
object Vault {
    private const val ALIAS = "musenger_store"
    private val MAGIC = "MSG1".toByteArray()
    private const val IV = 12

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build(),
        )
        return gen.generateKey()
    }

    fun sealed(bytes: ByteArray) = bytes.size > MAGIC.size + IV && MAGIC.indices.all { bytes[it] == MAGIC[it] }

    fun seal(text: String): ByteArray {
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, key())
        return MAGIC + c.iv + c.doFinal(text.toByteArray())
    }

    /** Stores written before encryption are plain JSON and are returned as they are. */
    fun open(bytes: ByteArray): String {
        if (!sealed(bytes)) return String(bytes)
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, bytes, MAGIC.size, IV))
        val start = MAGIC.size + IV
        return String(c.doFinal(bytes, start, bytes.size - start))
    }
}
