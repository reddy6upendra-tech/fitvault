package com.fitvault.app.data.local.prefs

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.fitvault.app.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class SecureApiKeyStore(context: Context) {
    private val appContext = context.applicationContext

    @Suppress("DEPRECATION")
    private val prefs: SharedPreferences by lazy {
        runCatching {
            val masterKey = MasterKey.Builder(appContext)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            EncryptedSharedPreferences.create(
                appContext,
                PREFS_FILE_NAME,
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        }.getOrElse {
            appContext.getSharedPreferences("${PREFS_FILE_NAME}_fallback", Context.MODE_PRIVATE)
        }
    }

    private val _customKeyFlow = MutableStateFlow(readCustomKey())
    val customKeyFlow: StateFlow<String> = _customKeyFlow.asStateFlow()

    private fun readCustomKey(): String {
        return prefs.getString(KEY_CUSTOM_GEMINI, "")?.trim().orEmpty()
    }

    fun getEffectiveApiKey(): String {
        val custom = _customKeyFlow.value.ifBlank { readCustomKey() }
        return custom.ifBlank { BuildConfig.GEMINI_API_KEY.trim() }
    }

    fun getCustomApiKey(): String = _customKeyFlow.value

    fun hasBuildConfigKey(): Boolean = BuildConfig.GEMINI_API_KEY.isNotBlank()

    fun hasAnyApiKey(): Boolean = getEffectiveApiKey().isNotBlank()

    fun saveCustomApiKey(key: String) {
        val trimmed = key.trim()
        prefs.edit().putString(KEY_CUSTOM_GEMINI, trimmed).apply()
        _customKeyFlow.value = trimmed
    }

    fun clearCustomApiKey() {
        prefs.edit().remove(KEY_CUSTOM_GEMINI).apply()
        _customKeyFlow.value = ""
    }

    companion object {
        private const val PREFS_FILE_NAME = "fitvault_secure_prefs"
        private const val KEY_CUSTOM_GEMINI = "custom_gemini_api_key"
    }
}
