package org.cowpedia.app.data.gemini

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal class OrganizerAccessStore(context: Context) {
    private val preferences = context.getSharedPreferences("organizerAccess", Context.MODE_PRIVATE)
    private val alias = "cowpedia-organizer-code-v1"

    suspend fun read(origin: String): String? = withContext(Dispatchers.IO) {
        if (preferences.getString("origin", null) != origin) return@withContext null
        val blob = preferences.getString("code", null) ?: return@withContext null
        runCatching {
            val parts = blob.split(':', limit = 2)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            val secret = key(create = false) ?: return@withContext null
            cipher.init(Cipher.DECRYPT_MODE, secret, GCMParameterSpec(128, Base64.decode(parts[0], Base64.NO_WRAP)))
            cipher.updateAAD(origin.toByteArray(Charsets.UTF_8))
            cipher.doFinal(Base64.decode(parts[1], Base64.NO_WRAP)).toString(Charsets.UTF_8)
        }.getOrNull()
    }

    suspend fun remember(origin: String, code: String): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, checkNotNull(key(create = true)))
            cipher.updateAAD(origin.toByteArray(Charsets.UTF_8))
            val iv = Base64.encodeToString(cipher.iv, Base64.NO_WRAP)
            val data = Base64.encodeToString(cipher.doFinal(code.toByteArray(Charsets.UTF_8)), Base64.NO_WRAP)
            preferences.edit().putString("origin", origin).putString("code", "$iv:$data").commit()
        }.getOrDefault(false)
    }

    fun forget(origin: String) {
        if (preferences.getString("origin", null) == origin) preferences.edit().clear().apply()
    }

    private fun key(create: Boolean): SecretKey? {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val existing = store.getKey(alias, null) as? SecretKey
        if (existing != null || !create) return existing
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
            init(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build())
        }.generateKey()
    }
}
