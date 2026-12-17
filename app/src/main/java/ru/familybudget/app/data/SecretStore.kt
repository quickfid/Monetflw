package ru.familybudget.app.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.InvalidKeyException
import java.security.KeyStore
import java.security.UnrecoverableKeyException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Хранилище секретов (токен синхронизации): значение шифруется AES-GCM, ключ лежит в Android Keystore
 * и не покидает устройство. Файл с шифртекстом исключён из облачного бэкапа (см. res/xml/backup_rules.xml).
 */
class SecretStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
    private val keyLock = Any()

    fun get(name: String): String? {
        val raw = prefs.getString(name, null) ?: return null
        return runCatching {
            val data = Base64.decode(raw, Base64.NO_WRAP)
            if (data.size <= IV_SIZE) return null
            val iv = data.copyOfRange(0, IV_SIZE)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(TAG_BITS, iv))
            String(cipher.doFinal(data, IV_SIZE, data.size - IV_SIZE), Charsets.UTF_8)
        }.getOrNull()
    }

    fun put(name: String, value: String): Boolean {
        val encoded = runCatching {
            encrypt(value, resetKeyOnInvalid = true)
        }.getOrNull() ?: return false
        prefs.edit().putString(name, encoded).apply()
        return true
    }

    private fun encrypt(value: String, resetKeyOnInvalid: Boolean): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        try {
            cipher.init(Cipher.ENCRYPT_MODE, key())
        } catch (e: Exception) {
            if (resetKeyOnInvalid && (e is InvalidKeyException || e is UnrecoverableKeyException)) {
                resetKey()
                cipher.init(Cipher.ENCRYPT_MODE, key())
            } else {
                throw e
            }
        }
        val iv = cipher.iv
        return Base64.encodeToString(iv + cipher.doFinal(value.toByteArray(Charsets.UTF_8)), Base64.NO_WRAP)
    }

    private fun resetKey() = synchronized(keyLock) {
        runCatching {
            val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            if (ks.containsAlias(ALIAS)) ks.deleteEntry(ALIAS)
        }
    }

    private fun key(): SecretKey = synchronized(keyLock) {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = runCatching { ks.getKey(ALIAS, null) as? SecretKey }.getOrNull()
        if (existing != null) return@synchronized existing
        if (runCatching { ks.containsAlias(ALIAS) }.getOrDefault(false)) {
            runCatching { ks.deleteEntry(ALIAS) }
        }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        gen.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        gen.generateKey()
    }

    private companion object {
        const val FILE = "secrets"
        const val ALIAS = "family_budget_secrets"
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_SIZE = 12
        const val TAG_BITS = 128
    }
}
