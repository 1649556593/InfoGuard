package com.infoguard.app.core.crypto

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

object KeyStoreManager {

    private const val PROVIDER = "AndroidKeyStore"
    private const val ALIAS = "infoguard_master_key"
    private const val PREFS = "infoguard_secure"
    private const val WRAPPED_DB_KEY = "wrapped_db_key"
    private const val GCM_TAG_BITS = 128

    fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(PROVIDER).apply { load(null) }
        val existing = keyStore.getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry
        if (existing != null) return existing.secretKey

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, PROVIDER)
        generator.init(
            KeyGenParameterSpec.Builder(
                ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return generator.generateKey()
    }

    fun getOrCreateDbPassphrase(context: Context): ByteArray {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val stored = prefs.getString(WRAPPED_DB_KEY, null)
        val key = getOrCreateKey()

        if (stored != null) {
            return unwrap(key, Base64.decode(stored, Base64.NO_WRAP))
        }

        val passphrase = ByteArray(32).also { SecureRandom().nextBytes(it) }
        val wrapped = wrap(key, passphrase)
        prefs.edit()
            .putString(WRAPPED_DB_KEY, Base64.encodeToString(wrapped, Base64.NO_WRAP))
            .apply()
        return passphrase
    }

    fun encrypt(value: String): String {
        val key = getOrCreateKey()
        return Base64.encodeToString(wrap(key, value.toByteArray(Charsets.UTF_8)), Base64.NO_WRAP)
    }

    fun decrypt(value: String): String {
        val key = getOrCreateKey()
        return String(unwrap(key, Base64.decode(value, Base64.NO_WRAP)), Charsets.UTF_8)
    }

    private fun wrap(key: SecretKey, plain: ByteArray): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val iv = cipher.iv
        val cipherText = cipher.doFinal(plain)
        return iv + cipherText
    }

    private fun unwrap(key: SecretKey, blob: ByteArray): ByteArray {
        require(blob.size > 12) { "wrapped secret is too short" }
        val iv = blob.copyOfRange(0, 12)
        val cipherText = blob.copyOfRange(12, blob.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        return cipher.doFinal(cipherText)
    }
}
