package com.dirtymangotini.secondbrain.ai

import android.content.Context
import com.dirtymangotini.secondbrain.domain.ai.AiEngine
import com.dirtymangotini.secondbrain.domain.ai.AiProvider

/** What the store loaded. [apiKey] is for in-memory use only and is never shown or logged. */
data class StoredAiSettings(
    val provider: AiProvider,
    val baseUrl: String,
    val model: String,
    val apiKey: String?,
    val engine: AiEngine = AiEngine.BYOK
) {
    val hasKey: Boolean get() = !apiKey.isNullOrBlank()
}

/**
 * Provider choice, base URL and model name live in private preferences. The API key is
 * encrypted by [SecretCipher] before it is stored. This file is not part of exports,
 * JSON backups, Android backup or device transfer.
 */
class AiSettingsStore(
    context: Context,
    private val cipher: SecretCipher = KeystoreSecretCipher()
) {
    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): StoredAiSettings {
        val provider = AiProvider.fromId(prefs.getString(KEY_PROVIDER, null))
        val engine = AiEngine.fromId(prefs.getString(KEY_ENGINE, null))
        val baseUrl = prefs.getString(KEY_BASE_URL, "").orEmpty()
        val model = prefs.getString(KEY_MODEL, "").orEmpty()
        val stored = prefs.getString(KEY_SECRET, null)
        val apiKey = stored?.let { cipher.decrypt(it) }?.takeIf { it.isNotBlank() }
        // Keystore keys do not survive a reinstall or a keystore reset. Drop a ciphertext
        // that can no longer be read so the UI shows the plain "no key" state.
        if (stored != null && apiKey == null) {
            prefs.edit().remove(KEY_SECRET).apply()
        }
        return StoredAiSettings(provider = provider, baseUrl = baseUrl, model = model, apiKey = apiKey, engine = engine)
    }

    fun apiKey(): String? = prefs.getString(KEY_SECRET, null)
        ?.let { cipher.decrypt(it) }
        ?.takeIf { it.isNotBlank() }

    /**
     * Saves provider settings. A null or blank [newApiKey] keeps the saved key. The key is
     * encrypted before the preferences edit; a failure leaves the old settings in place.
     */
    fun save(
        provider: AiProvider,
        baseUrl: String,
        model: String,
        newApiKey: String?,
        engine: AiEngine = AiEngine.BYOK
    ) {
        val editor = prefs.edit()
            .putString(KEY_ENGINE, engine.id)
            .putString(KEY_PROVIDER, provider.id)
            .putString(KEY_BASE_URL, baseUrl.trim())
            .putString(KEY_MODEL, model.trim())
        if (!newApiKey.isNullOrBlank()) {
            val encrypted = cipher.encrypt(newApiKey.trim())
            editor.putString(KEY_SECRET, encrypted)
        }
        editor.apply()
    }

    fun clearKey() {
        prefs.edit().remove(KEY_SECRET).apply()
        cipher.clear()
    }

    companion object {
        const val PREFS_NAME = "ai_settings"
        private const val KEY_ENGINE = "engine"
        private const val KEY_PROVIDER = "provider"
        private const val KEY_BASE_URL = "base_url"
        private const val KEY_MODEL = "model"
        const val KEY_SECRET = "api_key_ciphertext"
    }
}
