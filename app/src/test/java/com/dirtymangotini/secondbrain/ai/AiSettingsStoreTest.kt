package com.dirtymangotini.secondbrain.ai

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.dirtymangotini.secondbrain.domain.ai.AiEngine
import com.dirtymangotini.secondbrain.domain.ai.AiProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AiSettingsStoreTest {

    private class FakeCipher(private val readable: Boolean = true) : SecretCipher {
        var cleared = false
        override fun encrypt(plain: String): String = "enc:" + plain.reversed()
        override fun decrypt(stored: String): String? {
            if (!readable || !stored.startsWith("enc:")) return null
            return stored.removePrefix("enc:").reversed()
        }
        override fun clear() {
            cleared = true
        }
    }

    @Test
    fun keyIsEncryptedInPreferencesAndDecryptedOnlyInMemory() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val prefs = context.getSharedPreferences(AiSettingsStore.PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
        val cipher = FakeCipher()
        val store = AiSettingsStore(context, cipher)

        assertFalse(store.load().hasKey)

        store.save(
            AiProvider.GEMINI,
            " https://generativelanguage.googleapis.com ",
            " gemini-test ",
            "my-secret-key"
        )
        val allValues = prefs.all.values.joinToString("|") { it.toString() }
        assertFalse(allValues.contains("my-secret-key"))
        assertTrue(prefs.getString(AiSettingsStore.KEY_SECRET, null)?.startsWith("enc:") == true)

        val loaded = store.load()
        assertEquals(AiProvider.GEMINI, loaded.provider)
        assertEquals("https://generativelanguage.googleapis.com", loaded.baseUrl)
        assertEquals("gemini-test", loaded.model)
        assertEquals("my-secret-key", loaded.apiKey)
        assertTrue(loaded.hasKey)

        // Saving other fields with a blank key keeps the encrypted key.
        store.save(AiProvider.ANTHROPIC, "https://api.anthropic.com", "claude-test", null)
        assertEquals("my-secret-key", store.apiKey())
        assertEquals(AiProvider.ANTHROPIC, store.load().provider)

        store.clearKey()
        assertNull(store.apiKey())
        assertTrue(cipher.cleared)
        assertNull(prefs.getString(AiSettingsStore.KEY_SECRET, null))
        assertFalse(store.load().hasKey)
        assertFalse(prefs.all.values.joinToString("|") { it.toString() }.contains("my-secret-key"))
    }

    @Test
    fun engineChoiceIsStoredSeparatelyAndOnDeviceNeedsNoKey() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val prefs = context.getSharedPreferences(AiSettingsStore.PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
        val store = AiSettingsStore(context, FakeCipher())

        assertEquals(AiEngine.BYOK, store.load().engine)
        store.save(AiProvider.OPENAI_COMPATIBLE, "", "", null, AiEngine.ON_DEVICE)
        val onDevice = store.load()
        assertEquals(AiEngine.ON_DEVICE, onDevice.engine)
        assertFalse(onDevice.hasKey)
        assertNull(onDevice.apiKey)

        store.save(AiProvider.ANTHROPIC, "https://api.anthropic.com", "claude-test", "secret-key", AiEngine.BYOK)
        val byok = store.load()
        assertEquals(AiEngine.BYOK, byok.engine)
        assertEquals("secret-key", byok.apiKey)
        assertFalse(prefs.all.values.joinToString("|") { it.toString() }.contains("secret-key"))
    }

    @Test
    fun unreadableCiphertextBecomesPlainNoKeyStateAndIsRemoved() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val prefs = context.getSharedPreferences(AiSettingsStore.PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
        prefs.edit()
            .putString("provider", AiProvider.OPENAI_COMPATIBLE.id)
            .putString("base_url", "https://api.openai.com/v1")
            .putString("model", "test-model")
            .putString(AiSettingsStore.KEY_SECRET, "enc:broken")
            .commit()

        val store = AiSettingsStore(context, FakeCipher(readable = false))
        val loaded = store.load()
        assertFalse(loaded.hasKey)
        assertNull(loaded.apiKey)
        assertNull(prefs.getString(AiSettingsStore.KEY_SECRET, null))
        assertEquals("https://api.openai.com/v1", loaded.baseUrl)
    }
}
