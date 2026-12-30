package com.example.data.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.example.data.model.StalkerConfig
import com.example.data.model.XtreamCredentials
import com.example.data.remote.StalkerPortalRepository
import com.example.data.remote.XtreamUrlBuilder
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Stores Xtream Codes credentials locally using Android Keystore AES-256-GCM encryption.
 * Never persists plaintext passwords or logs sensitive values.
 */
class CredentialStore(context: Context) {

    private val appContext = context.applicationContext
    private val prefs by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    fun saveCredentials(credentials: XtreamCredentials) {
        runCatching {
            val normalizedUrl = XtreamUrlBuilder.normalizeBaseUrl(credentials.serverUrl)
            val encryptedUrl = encrypt(normalizedUrl)
            val encryptedUser = encrypt(credentials.username.trim())
            val encryptedPass = encrypt(credentials.password)

            prefs.edit()
                .putString(KEY_SERVER_URL, encryptedUrl)
                .putString(KEY_USERNAME, encryptedUser)
                .putString(KEY_PASSWORD, encryptedPass)
                .apply()
        }
    }

    fun getCredentials(): XtreamCredentials? = runCatching {
        val urlEnc = prefs.getString(KEY_SERVER_URL, null) ?: return null
        val userEnc = prefs.getString(KEY_USERNAME, null) ?: return null
        val passEnc = prefs.getString(KEY_PASSWORD, null) ?: return null

        val url = decrypt(urlEnc) ?: return null
        val user = decrypt(userEnc) ?: return null
        val pass = decrypt(passEnc) ?: return null
        if (url.isBlank() || user.isBlank() || pass.isBlank()) return null

        XtreamCredentials(serverUrl = url, username = user, password = pass)
    }.getOrNull()

    fun clear() {
        runCatching { prefs.edit().clear().apply() }
    }

    fun saveStalkerConfig(config: StalkerConfig) {
        runCatching {
            val normalizedUrl = StalkerPortalRepository.normalizePortalUrl(config.portalUrl) ?: return
            val normalizedMac = StalkerPortalRepository.normalizeMacAddress(config.macAddress) ?: return
            prefs.edit()
                .putString(KEY_STALKER_URL, encrypt(normalizedUrl))
                .putString(KEY_STALKER_MAC, encrypt(normalizedMac))
                .apply()
        }
    }

    fun getStalkerConfig(): StalkerConfig? = runCatching {
        val urlEnc = prefs.getString(KEY_STALKER_URL, null) ?: return null
        val macEnc = prefs.getString(KEY_STALKER_MAC, null) ?: return null
        val url = decrypt(urlEnc) ?: return null
        val mac = decrypt(macEnc) ?: return null
        if (url.isBlank() || mac.isBlank()) return null
        StalkerConfig(portalUrl = url, macAddress = mac)
    }.getOrNull()

    fun clearStalkerConfig() {
        runCatching {
            prefs.edit()
                .remove(KEY_STALKER_URL)
                .remove(KEY_STALKER_MAC)
                .apply()
        }
    }

    @Volatile
    private var cachedSecretKey: SecretKey? = null

    private fun getOrCreateSecretKey(): SecretKey {
        cachedSecretKey?.let { return it }
        synchronized(this) {
            cachedSecretKey?.let { return it }
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
            if (existing != null) {
                cachedSecretKey = existing
                return existing
            }

            val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
            val spec = KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
            keyGenerator.init(spec)
            val created = keyGenerator.generateKey()
            cachedSecretKey = created
            return created
        }
    }

    private fun encrypt(plainText: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
        val iv = cipher.iv
        val cipherBytes = cipher.doFinal(plainText.toByteArray(StandardCharsets.UTF_8))
        val combined = ByteArray(iv.size + cipherBytes.size)
        System.arraycopy(iv, 0, combined, 0, iv.size)
        System.arraycopy(cipherBytes, 0, combined, iv.size, cipherBytes.size)
        return Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    private fun decrypt(encoded: String): String? = runCatching {
        val combined = Base64.decode(encoded, Base64.NO_WRAP)
        if (combined.size <= GCM_IV_LENGTH) return null
        val iv = combined.copyOfRange(0, GCM_IV_LENGTH)
        val cipherBytes = combined.copyOfRange(GCM_IV_LENGTH, combined.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        val spec = GCMParameterSpec(GCM_TAG_LENGTH, iv)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(), spec)
        String(cipher.doFinal(cipherBytes), StandardCharsets.UTF_8)
    }.getOrNull()

    private companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val KEY_ALIAS = "my_android_tv_xtream_key"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val GCM_IV_LENGTH = 12
        const val GCM_TAG_LENGTH = 128
        const val PREFS_NAME = "secure_xtream_creds"
        const val KEY_SERVER_URL = "srv_enc"
        const val KEY_USERNAME = "usr_enc"
        const val KEY_PASSWORD = "pwd_enc"
        const val KEY_STALKER_URL = "stalker_url_enc"
        const val KEY_STALKER_MAC = "stalker_mac_enc"
    }
}
