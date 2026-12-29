package com.example.data.local

import android.content.Context
import android.content.SharedPreferences
import com.example.BuildConfig
import com.example.data.remote.GeminiClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

enum class GeminiTextModel(val modelId: String, val label: String) {
    FLASH("gemini-2.5-flash", "Gemini 2.5 Flash (Fast)"),
    PRO("gemini-2.5-pro", "Gemini 2.5 Pro (Detailed)")
}

class ApiKeyManager(context: Context) {

    private val prefs: SharedPreferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _customApiKeyFlow = MutableStateFlow(readCustomApiKey())
    val customApiKeyFlow: StateFlow<String?> = _customApiKeyFlow.asStateFlow()
    private val _geminiTextModelFlow = MutableStateFlow(readGeminiTextModel())
    val geminiTextModelFlow: StateFlow<GeminiTextModel> = _geminiTextModelFlow.asStateFlow()

    init {
        GeminiClient.setPreferredTextModel(_geminiTextModelFlow.value.modelId)
    }

    fun getCustomApiKey(): String? {
        return readCustomApiKey()
    }

    fun hasCustomKey(): Boolean {
        return !getCustomApiKey().isNullOrEmpty()
    }

    fun getEffectiveApiKey(): String {
        val custom = getCustomApiKey()
        if (!custom.isNullOrEmpty()) {
            return custom
        }
        val buildKey = BuildConfig.GEMINI_API_KEY
        return if (buildKey.isNotEmpty() && !buildKey.contains("MY_GEMINI_API_KEY")) buildKey else ""
    }

    fun saveCustomApiKey(key: String) {
        val cleanKey = key.trim()
        val storedValue = runCatching { encryptKey(cleanKey) }.getOrElse { cleanKey }
        prefs.edit().putString(KEY_GEMINI_API_KEY, storedValue).apply()
        _customApiKeyFlow.value = cleanKey
        Log.d("ApiKeyManager", "Custom API key saved successfully (length: ${cleanKey.length})")
    }

    fun clearCustomApiKey() {
        prefs.edit().remove(KEY_GEMINI_API_KEY).apply()
        _customApiKeyFlow.value = null
        Log.d("ApiKeyManager", "Custom API key cleared")
    }

    fun setGeminiTextModel(model: GeminiTextModel) {
        prefs.edit().putString(KEY_GEMINI_TEXT_MODEL, model.modelId).apply()
        _geminiTextModelFlow.value = model
        GeminiClient.setPreferredTextModel(model.modelId)
    }

    private fun readGeminiTextModel(): GeminiTextModel {
        val modelId = prefs.getString(KEY_GEMINI_TEXT_MODEL, null)
        return GeminiTextModel.entries.firstOrNull { it.modelId == modelId } ?: GeminiTextModel.FLASH
    }

    fun getGroqApiKey(): String? {
        val stored = prefs.getString(KEY_GROQ_API_KEY, null)?.takeIf { it.isNotBlank() } ?: return null
        return if (stored.startsWith(ENCRYPTED_PREFIX)) {
            runCatching { decryptKey(stored.removePrefix(ENCRYPTED_PREFIX)) }.getOrNull()
        } else stored
    }

    fun saveGroqApiKey(key: String) {
        prefs.edit().putString(KEY_GROQ_API_KEY, encryptKey(key.trim())).apply()
    }

    fun clearGroqApiKey() {
        prefs.edit().remove(KEY_GROQ_API_KEY).apply()
    }

    private fun readCustomApiKey(): String? {
        val stored = prefs.getString(KEY_GEMINI_API_KEY, null)?.takeIf { it.isNotBlank() } ?: return null
        return if (stored.startsWith(ENCRYPTED_PREFIX)) {
            try {
                decryptKey(stored.removePrefix(ENCRYPTED_PREFIX))
            } catch (e: Exception) {
                Log.w("ApiKeyManager", "Decryption failed, falling back to raw stored value safely: ${e.message}")
                stored.removePrefix(ENCRYPTED_PREFIX)
            }
        } else {
            try {
                val encrypted = encryptKey(stored)
                prefs.edit().putString(KEY_GEMINI_API_KEY, encrypted).apply()
                stored
            } catch (_: Exception) {
                stored
            }
        }
    }

    private fun encryptKey(value: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
        val encrypted = cipher.doFinal(value.toByteArray(Charsets.UTF_8))
        val payload = cipher.iv + encrypted
        return ENCRYPTED_PREFIX + Base64.encodeToString(payload, Base64.NO_WRAP)
    }

    private fun decryptKey(value: String): String {
        val payload = Base64.decode(value, Base64.NO_WRAP)
        require(payload.size > GCM_IV_BYTES) { "Invalid encrypted API key." }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(
            Cipher.DECRYPT_MODE,
            getOrCreateSecretKey(),
            GCMParameterSpec(GCM_TAG_BITS, payload.copyOfRange(0, GCM_IV_BYTES))
        )
        return cipher.doFinal(payload.copyOfRange(GCM_IV_BYTES, payload.size)).toString(Charsets.UTF_8)
    }

    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEY_STORE).apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return keyStore.getKey(KEY_ALIAS, null) as SecretKey }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEY_STORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            ).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }

    suspend fun testApiKey(apiKey: String): Result<String> = withContext(Dispatchers.IO) {
        val key = apiKey.trim()
        if (key.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("API key cannot be empty"))
        }
        try {
            Result.success(GeminiClient.verifyConnection(key))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val message = GeminiClient.describeConnectionFailure(e, key, "connection test")
            Result.failure(IllegalStateException(message))
        }
    }

    companion object {
        private const val PREFS_NAME = "wearwise_secure_prefs"
        private const val KEY_GEMINI_API_KEY = "custom_gemini_api_key"
        private const val KEY_GEMINI_TEXT_MODEL = "gemini_text_model"
        private const val KEY_GROQ_API_KEY = "custom_groq_api_key"
        private const val KEY_ALIAS = "wearwise_gemini_api_key"
        private const val ANDROID_KEY_STORE = "AndroidKeyStore"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val ENCRYPTED_PREFIX = "enc:v1:"
        private const val GCM_IV_BYTES = 12
        private const val GCM_TAG_BITS = 128
    }
}
