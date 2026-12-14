package org.example.mirrorchyan_ops.data.auth

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.core.content.edit
import com.google.gson.Gson
import com.google.gson.JsonSyntaxException
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * 用 AndroidKeyStore 的 AES/GCM 密钥加密 JWT 后再写入 SharedPreferences。
 * 不使用已废弃的 security-crypto 库。
 */
class KeystoreTokenStore(context: Context) : TokenStore {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val gson = Gson()

    override fun loadTokens(): AuthTokens? = synchronized(this) {
        val payload = prefs.getString(KEY_TOKENS, null) ?: return null
        return try {
            val json = decrypt(payload)
            gson.fromJson(json, StoredTokens::class.java)?.toAuthTokens()
        } catch (_: Exception) {
            prefs.edit(commit = true) { remove(KEY_TOKENS) }
            null
        }
    }

    override fun saveTokens(tokens: AuthTokens) {
        synchronized(this) {
            val stored = StoredTokens(tokens.accessToken, tokens.refreshToken)
            val encrypted = encrypt(gson.toJson(stored))
            prefs.edit(commit = true) { putString(KEY_TOKENS, encrypted) }
        }
    }

    override fun loadProfile(): UserProfile? = synchronized(this) {
        val json = prefs.getString(KEY_PROFILE, null) ?: return null
        return try {
            gson.fromJson(json, StoredProfile::class.java)?.toUserProfile()
        } catch (_: JsonSyntaxException) {
            null
        }
    }

    override fun saveProfile(profile: UserProfile) {
        synchronized(this) {
            val stored = StoredProfile(
                username = profile.username,
                displayName = profile.displayName,
                roles = profile.roles,
                permissions = profile.permissions,
            )
            prefs.edit(commit = true) { putString(KEY_PROFILE, gson.toJson(stored)) }
        }
    }

    override fun clear() {
        synchronized(this) {
            prefs.edit(commit = true) { clear() }
        }
    }

    private fun encrypt(plainText: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = cipher.iv
        val cipherText = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        return "${Base64.encodeToString(iv, Base64.NO_WRAP)}:" +
            Base64.encodeToString(cipherText, Base64.NO_WRAP)
    }

    private fun decrypt(payload: String): String {
        val parts = payload.split(':', limit = 2)
        require(parts.size == 2) { "invalid payload" }
        val iv = Base64.decode(parts[0], Base64.NO_WRAP)
        val cipherText = Base64.decode(parts[1], Base64.NO_WRAP)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
        return String(cipher.doFinal(cipherText), Charsets.UTF_8)
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return generator.generateKey()
    }

    private data class StoredTokens(
        val accessToken: String? = null,
        val refreshToken: String? = null,
    ) {
        fun toAuthTokens(): AuthTokens? {
            if (accessToken.isNullOrBlank() || refreshToken.isNullOrBlank()) return null
            return AuthTokens(accessToken, refreshToken)
        }
    }

    private data class StoredProfile(
        val username: String? = null,
        val displayName: String? = null,
        val roles: List<String>? = null,
        val permissions: List<String>? = null,
    ) {
        fun toUserProfile() = UserProfile(
            username = username,
            displayName = displayName,
            roles = roles.orEmpty(),
            permissions = permissions.orEmpty(),
        )
    }

    private companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val KEY_ALIAS = "mrc_tool_session_key"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val GCM_TAG_BITS = 128
        const val PREFS_NAME = "mrc_auth"
        const val KEY_TOKENS = "tokens"
        const val KEY_PROFILE = "profile"
    }
}
