package com.infoguard.app.core.data.file

import android.content.Context
import com.infoguard.app.core.crypto.KeyStoreManager
import java.io.File
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class EncryptedFileStore(context: Context) {

    private val appContext = context.applicationContext
    private val key: SecretKey by lazy { KeyStoreManager.getOrCreateKey() }

    fun save(relativePath: String, plain: ByteArray): String {
        val file = File(appContext.filesDir, relativePath)
        file.parentFile?.mkdirs()

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val iv = cipher.iv
        val cipherText = cipher.doFinal(plain)
        file.writeBytes(iv + cipherText)
        return relativePath
    }

    fun read(relativePath: String): ByteArray {
        val blob = File(appContext.filesDir, relativePath).readBytes()
        require(blob.size > 12) { "encrypted file is too short" }
        val iv = blob.copyOfRange(0, 12)
        val cipherText = blob.copyOfRange(12, blob.size)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
        return cipher.doFinal(cipherText)
    }

    fun exists(relativePath: String): Boolean = File(appContext.filesDir, relativePath).exists()

    fun delete(relativePath: String): Boolean = File(appContext.filesDir, relativePath).delete()
}
