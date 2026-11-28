package com.infoguard.app.core.settings

import android.content.Context
import com.infoguard.app.core.crypto.KeyStoreManager

class SecureSettings(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences("infoguard_settings", Context.MODE_PRIVATE)

    var apiKey: String
        get() = prefs.getString(KEY_API, null)
            ?.let { runCatching { KeyStoreManager.decrypt(it) }.getOrNull() }
            .orEmpty()
        set(value) {
            val encrypted = if (value.isBlank()) null else KeyStoreManager.encrypt(value.trim())
            prefs.edit().putString(KEY_API, encrypted).apply()
        }

    var baseUrl: String
        get() = prefs.getString(KEY_BASE_URL, null)?.takeIf { it.isNotBlank() } ?: DEFAULT_BASE_URL
        set(value) {
            prefs.edit().putString(KEY_BASE_URL, value.trim().ifBlank { DEFAULT_BASE_URL }).apply()
        }

    var model: String
        get() = prefs.getString(KEY_MODEL, null)?.takeIf { it.isNotBlank() } ?: DEFAULT_MODEL
        set(value) {
            prefs.edit().putString(KEY_MODEL, value.trim().ifBlank { DEFAULT_MODEL }).apply()
        }

    var localOnly: Boolean
        get() = prefs.getBoolean(KEY_LOCAL_ONLY, false)
        set(value) {
            prefs.edit().putBoolean(KEY_LOCAL_ONLY, value).apply()
        }

    var askBeforeUpload: Boolean
        get() = prefs.getBoolean(KEY_ASK_BEFORE_UPLOAD, true)
        set(value) {
            prefs.edit().putBoolean(KEY_ASK_BEFORE_UPLOAD, value).apply()
        }

    val cloudConfigured: Boolean
        get() = !localOnly && apiKey.isNotBlank()

    companion object {
        private const val KEY_API = "cloud_api_key"
        private const val KEY_BASE_URL = "cloud_base_url"
        private const val KEY_MODEL = "cloud_model"
        private const val KEY_LOCAL_ONLY = "local_only"
        private const val KEY_ASK_BEFORE_UPLOAD = "ask_before_upload"

        const val DEFAULT_BASE_URL = "https://dashscope.aliyuncs.com/compatible-mode/v1"
        const val DEFAULT_MODEL = "qwen-plus"
    }
}
