package com.nira.assistant.data.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.nira.assistant.data.model.AiProviderType
import java.nio.ByteBuffer
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Encrypts API keys at rest using Android Keystore AES-256-GCM and stores
 * ciphertext only in app-private storage. Never logs keys or plaintext values.
 */
class KeystoreVault(context: Context) {

    private val prefs = context.getSharedPreferences("nira_secure_vault", Context.MODE_PRIVATE)
    private val keyAlias = "nira_master_aes_key_v1"
    private val androidKeyStore = "AndroidKeyStore"
    private val transformation = "AES/GCM/NoPadding"

    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(androidKeyStore).apply { load(null) }
        val existing = keyStore.getKey(keyAlias, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, androidKeyStore)
        val spec = KeyGenParameterSpec.Builder(
            keyAlias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    private fun encrypt(plainText: String): String {
        val cipher = Cipher.getInstance(transformation)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
        val iv = cipher.iv
        val cipherBytes = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        val buffer = ByteBuffer.allocate(4 + iv.size + cipherBytes.size)
        buffer.putInt(iv.size)
        buffer.put(iv)
        buffer.put(cipherBytes)
        return Base64.encodeToString(buffer.array(), Base64.NO_WRAP)
    }

    private fun decrypt(encoded: String): String? {
        return try {
            val raw = Base64.decode(encoded, Base64.NO_WRAP)
            val buffer = ByteBuffer.wrap(raw)
            val ivLen = buffer.int
            if (ivLen <= 0 || ivLen > 32) return null
            val iv = ByteArray(ivLen)
            buffer.get(iv)
            val cipherBytes = ByteArray(buffer.remaining())
            buffer.get(cipherBytes)

            val cipher = Cipher.getInstance(transformation)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
        } catch (_: Exception) {
            null
        }
    }

    fun saveApiKey(provider: AiProviderType, apiKey: String) {
        val trimmed = apiKey.trim()
        if (trimmed.isEmpty()) {
            removeApiKey(provider)
            return
        }
        prefs.edit().putString("key_${provider.name}", encrypt(trimmed)).apply()
    }

    fun getApiKey(provider: AiProviderType): String? {
        val encoded = prefs.getString("key_${provider.name}", null) ?: return null
        return decrypt(encoded)
    }

    fun hasApiKey(provider: AiProviderType): Boolean = !getApiKey(provider).isNullOrBlank()

    fun removeApiKey(provider: AiProviderType) {
        prefs.edit().remove("key_${provider.name}").apply()
    }

    fun saveModelId(provider: AiProviderType, modelId: String) {
        val cleaned = modelId.trim().ifEmpty { provider.defaultModel }
        prefs.edit().putString("model_${provider.name}", cleaned).apply()
    }

    fun getModelId(provider: AiProviderType): String {
        return prefs.getString("model_${provider.name}", provider.defaultModel) ?: provider.defaultModel
    }

    fun setOpenAiEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("openai_explicit_enabled", enabled).apply()
    }

    fun isOpenAiEnabled(): Boolean {
        return prefs.getBoolean("openai_explicit_enabled", false)
    }

    fun saveCalendarAccessToken(token: String) {
        val cleaned = token.trim()
        if (cleaned.isEmpty()) {
            prefs.edit().remove("google_calendar_token").apply()
        } else {
            prefs.edit().putString("google_calendar_token", encrypt(cleaned)).apply()
        }
    }

    fun getCalendarAccessToken(): String? {
        val encoded = prefs.getString("google_calendar_token", null) ?: return null
        return decrypt(encoded)
    }

    fun clearAllSecrets() {
        prefs.edit().clear().apply()
    }
}
