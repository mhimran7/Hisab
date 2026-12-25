package com.hisabnest.app.data.prefs

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import dagger.hilt.android.qualifiers.ApplicationContext
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Holds the SQLCipher passphrase. A random passphrase is generated once,
 * encrypted with an Android Keystore AES-GCM key that never leaves the
 * device, and only the ciphertext is stored. The passphrase itself is
 * never written to disk in plain form and never logged.
 */
@Singleton
class SecureStore @Inject constructor(
    @ApplicationContext context: Context
) {
    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    @Synchronized
    fun databasePassphrase(): ByteArray {
        val storedIv = prefs.getString(KEY_IV, null)
        val storedCiphertext = prefs.getString(KEY_CIPHERTEXT, null)
        if (storedIv != null && storedCiphertext != null) {
            val iv = Base64.decode(storedIv, Base64.NO_WRAP)
            val ciphertext = Base64.decode(storedCiphertext, Base64.NO_WRAP)
            return decrypt(iv, ciphertext)
        }

        val random = ByteArray(32)
        SecureRandom().nextBytes(random)
        // Base64 text bytes: safe passphrase material with no zero bytes.
        val passphrase = Base64.encode(random, Base64.NO_WRAP)
        val (iv, ciphertext) = encrypt(passphrase)
        prefs.edit()
            .putString(KEY_IV, Base64.encodeToString(iv, Base64.NO_WRAP))
            .putString(KEY_CIPHERTEXT, Base64.encodeToString(ciphertext, Base64.NO_WRAP))
            .commit()
        return passphrase
    }

    /**
     * M6: stores the auto-backup password encrypted with the Keystore
     * key, so scheduled backups can encrypt without asking each time.
     * The user still needs to remember it to restore on another phone.
     */
    @Synchronized
    fun setAutoBackupPassword(password: String?) {
        if (password.isNullOrEmpty()) {
            prefs.edit()
                .remove(KEY_AUTO_IV)
                .remove(KEY_AUTO_CIPHERTEXT)
                .apply()
            return
        }
        val (iv, ciphertext) = encrypt(password.toByteArray(Charsets.UTF_8))
        prefs.edit()
            .putString(KEY_AUTO_IV, Base64.encodeToString(iv, Base64.NO_WRAP))
            .putString(
                KEY_AUTO_CIPHERTEXT,
                Base64.encodeToString(ciphertext, Base64.NO_WRAP)
            )
            .apply()
    }

    @Synchronized
    fun autoBackupPassword(): String? {
        val storedIv = prefs.getString(KEY_AUTO_IV, null) ?: return null
        val storedCiphertext = prefs.getString(KEY_AUTO_CIPHERTEXT, null)
            ?: return null
        return runCatching {
            String(
                decrypt(
                    Base64.decode(storedIv, Base64.NO_WRAP),
                    Base64.decode(storedCiphertext, Base64.NO_WRAP)
                ),
                Charsets.UTF_8
            )
        }.getOrNull()
    }

    // ---- M7 app lock (kit 5.21) ----

    /**
     * Stores the PBKDF2 PIN record (see domain/PinHasher) encrypted with
     * the Keystore key. The plain PIN is never stored or logged.
     */
    @Synchronized
    fun setPinRecord(record: String?) {
        if (record.isNullOrBlank()) {
            prefs.edit()
                .remove(KEY_PIN_IV)
                .remove(KEY_PIN_CIPHERTEXT)
                .apply()
            return
        }
        val (iv, ciphertext) = encrypt(record.toByteArray(Charsets.UTF_8))
        prefs.edit()
            .putString(KEY_PIN_IV, Base64.encodeToString(iv, Base64.NO_WRAP))
            .putString(
                KEY_PIN_CIPHERTEXT,
                Base64.encodeToString(ciphertext, Base64.NO_WRAP)
            )
            .apply()
    }

    @Synchronized
    fun pinRecord(): String? {
        val storedIv = prefs.getString(KEY_PIN_IV, null) ?: return null
        val storedCiphertext = prefs.getString(KEY_PIN_CIPHERTEXT, null)
            ?: return null
        return runCatching {
            String(
                decrypt(
                    Base64.decode(storedIv, Base64.NO_WRAP),
                    Base64.decode(storedCiphertext, Base64.NO_WRAP)
                ),
                Charsets.UTF_8
            )
        }.getOrNull()
    }

    fun hasPin(): Boolean = pinRecord() != null

    // ---- M9 Gemini API key (kit 5.16) ----

    /**
     * The user's own Gemini API key, encrypted with the Keystore key.
     * It is never written to the database, a backup file, cloud sync
     * or a log, and the UI only ever shows it masked.
     */
    @Synchronized
    fun setGeminiApiKey(apiKey: String?) {
        if (apiKey.isNullOrBlank()) {
            prefs.edit()
                .remove(KEY_GEMINI_IV)
                .remove(KEY_GEMINI_CIPHERTEXT)
                .apply()
            return
        }
        val (iv, ciphertext) = encrypt(apiKey.trim().toByteArray(Charsets.UTF_8))
        prefs.edit()
            .putString(KEY_GEMINI_IV, Base64.encodeToString(iv, Base64.NO_WRAP))
            .putString(
                KEY_GEMINI_CIPHERTEXT,
                Base64.encodeToString(ciphertext, Base64.NO_WRAP)
            )
            .apply()
    }

    @Synchronized
    fun geminiApiKey(): String? {
        val storedIv = prefs.getString(KEY_GEMINI_IV, null) ?: return null
        val storedCiphertext =
            prefs.getString(KEY_GEMINI_CIPHERTEXT, null) ?: return null
        return runCatching {
            String(
                decrypt(
                    Base64.decode(storedIv, Base64.NO_WRAP),
                    Base64.decode(storedCiphertext, Base64.NO_WRAP)
                ),
                Charsets.UTF_8
            )
        }.getOrNull()?.takeIf { it.isNotBlank() }
    }

    fun hasGeminiApiKey(): Boolean = geminiApiKey() != null

    /** Masked form for display, e.g. "AIza…x7Qp". Never the full key. */
    fun maskedGeminiApiKey(): String? {
        val key = geminiApiKey() ?: return null
        return if (key.length <= 8) "••••" else
            key.take(4) + "…" + key.takeLast(4)
    }

    /** Consecutive wrong-PIN count and lockout deadline (not secrets). */
    @Synchronized
    fun failedPinAttempts(): Int = prefs.getInt(KEY_FAILED_ATTEMPTS, 0)

    @Synchronized
    fun pinLockoutUntil(): Long = prefs.getLong(KEY_LOCKOUT_UNTIL, 0L)

    @Synchronized
    fun setPinFailureState(failedAttempts: Int, lockoutUntil: Long) {
        prefs.edit()
            .putInt(KEY_FAILED_ATTEMPTS, failedAttempts.coerceAtLeast(0))
            .putLong(KEY_LOCKOUT_UNTIL, lockoutUntil.coerceAtLeast(0L))
            .apply()
    }

    @Synchronized
    fun clearPinFailureState() = setPinFailureState(0, 0L)

    /**
     * M7 reset: remove the PIN and auto-backup password. The database
     * passphrase is deliberately kept - the (now emptied) database file
     * is encrypted with it, and replacing it would make the file
     * unreadable on the next launch.
     */
    @Synchronized
    fun clearUserSecrets() {
        prefs.edit()
            .remove(KEY_PIN_IV)
            .remove(KEY_PIN_CIPHERTEXT)
            .remove(KEY_FAILED_ATTEMPTS)
            .remove(KEY_LOCKOUT_UNTIL)
            .remove(KEY_AUTO_IV)
            .remove(KEY_AUTO_CIPHERTEXT)
            .remove(KEY_GEMINI_IV)
            .remove(KEY_GEMINI_CIPHERTEXT)
            .apply()
    }

    private fun encrypt(plain: ByteArray): Pair<ByteArray, ByteArray> {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        return cipher.iv to cipher.doFinal(plain)
    }

    private fun decrypt(iv: ByteArray, ciphertext: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
        return cipher.doFinal(ciphertext)
    }

    private fun secretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.let {
            return it.secretKey
        }
        val generator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            ANDROID_KEYSTORE
        )
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    private companion object {
        const val PREFS_NAME = "secure_store"
        const val KEY_ALIAS = "hisabnest_db_key"
        const val KEY_IV = "db_passphrase_iv"
        const val KEY_CIPHERTEXT = "db_passphrase_ciphertext"
        const val KEY_AUTO_IV = "auto_backup_iv"
        const val KEY_AUTO_CIPHERTEXT = "auto_backup_ciphertext"
        const val KEY_PIN_IV = "pin_record_iv"
        const val KEY_PIN_CIPHERTEXT = "pin_record_ciphertext"
        const val KEY_GEMINI_IV = "gemini_key_iv"
        const val KEY_GEMINI_CIPHERTEXT = "gemini_key_ciphertext"
        const val KEY_FAILED_ATTEMPTS = "pin_failed_attempts"
        const val KEY_LOCKOUT_UNTIL = "pin_lockout_until"
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val GCM_TAG_BITS = 128
    }
}
