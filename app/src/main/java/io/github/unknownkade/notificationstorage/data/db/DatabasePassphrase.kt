package io.github.unknownkade.notificationstorage.data.db

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Log
import java.io.File
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Provides the SQLCipher passphrase. A random 32-byte passphrase is generated once and stored
 * in no-backup storage, wrapped (AES-GCM) by a key that never leaves the Android Keystore.
 */
object DatabasePassphrase {
    private const val TAG = "DatabasePassphrase"
    private const val KEYSTORE = "AndroidKeyStore"
    private const val KEY_ALIAS = "notification_db_passphrase_wrap"
    private const val WRAPPED_FILE = "db_passphrase.bin"
    private const val IV_LENGTH = 12
    private const val TAG_BITS = 128

    fun get(context: Context): ByteArray {
        val file = File(context.noBackupFilesDir, WRAPPED_FILE)
        if (file.exists()) {
            try {
                return unwrap(file.readBytes())
            } catch (e: PassphraseLostException) {
                // The Keystore key is gone or no longer matches (for example after a restore to a
                // new device), so the existing database can never be opened again. Start over.
                // Any other failure is rethrown rather than treated as loss, so a transient
                // Keystore error can't delete the user's history.
                Log.w(TAG, "Stored passphrase can't be unwrapped; resetting the database", e)
                context.deleteDatabase(AppDatabase.FILE_NAME)
                file.delete()
            }
        }
        val passphrase = ByteArray(32).also { SecureRandom().nextBytes(it) }
        file.writeBytes(wrap(passphrase))
        return passphrase
    }

    private fun wrap(plain: ByteArray): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, wrappingKey())
        return cipher.iv + cipher.doFinal(plain)
    }

    private fun unwrap(stored: ByteArray): ByteArray {
        val keyStore = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        val key = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
            ?: throw PassphraseLostException("Wrapping key missing", null)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, stored, 0, IV_LENGTH))
        return try {
            cipher.doFinal(stored, IV_LENGTH, stored.size - IV_LENGTH)
        } catch (e: AEADBadTagException) {
            throw PassphraseLostException("Wrapping key doesn't match the stored passphrase", e)
        }
    }

    private class PassphraseLostException(message: String, cause: Throwable?) : Exception(message, cause)

    private fun wrappingKey(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return generator.generateKey()
    }
}
