package com.hmashik.nexacloud.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Hardware-backed Android Keystore helper used to generate and protect
 * the per-device local encryption key for TDLib's encrypted SQLite session store.
 */
@Singleton
class KeystoreCryptoManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val keyStore: KeyStore by lazy {
        KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
    }
    private val keyFile = File(context.noBackupFilesDir, "tdlib_session.key.enc")

    fun getOrCreateTdLibEncryptionKey(): ByteArray {
        synchronized(this) {
            if (keyFile.exists()) {
                runCatching {
                    val encoded = keyFile.readText(Charsets.UTF_8)
                    return decryptBytes(encoded)
                }
            }
            val rawKey = ByteArray(32).apply { SecureRandom().nextBytes(this) }
            val encrypted = encryptBytes(rawKey)
            keyFile.parentFile?.mkdirs()
            keyFile.writeText(encrypted, Charsets.UTF_8)
            return rawKey
        }
    }

    fun clearTdLibEncryptionKey() {
        synchronized(this) {
            if (keyFile.exists()) keyFile.delete()
        }
    }

    fun encryptFile(source: File, destination: File) {
        require(source.exists() && source.isFile) { "Source file missing for vault encryption." }
        destination.parentFile?.mkdirs()
        val key = getOrCreateSecretKey(VAULT_KEY_ALIAS)
        val buffer = ByteArray(64 * 1024)
        java.io.BufferedInputStream(source.inputStream()).use { bis ->
            java.io.DataOutputStream(java.io.BufferedOutputStream(destination.outputStream())).use { dos ->
                while (true) {
                    val read = bis.read(buffer)
                    if (read <= 0) break
                    val cipher = Cipher.getInstance(TRANSFORMATION)
                    cipher.init(Cipher.ENCRYPT_MODE, key)
                    val iv = cipher.iv
                    val plainChunk = if (read == buffer.size) buffer else buffer.copyOf(read)
                    val encryptedChunk = cipher.doFinal(plainChunk)
                    dos.writeInt(encryptedChunk.size)
                    dos.writeByte(iv.size)
                    dos.write(iv)
                    dos.write(encryptedChunk)
                }
                dos.writeInt(-1)
            }
        }
    }

    fun decryptFile(encrypted: File, destination: File) {
        require(encrypted.exists() && encrypted.isFile) { "Encrypted vault file missing." }
        destination.parentFile?.mkdirs()
        val key = getOrCreateSecretKey(VAULT_KEY_ALIAS)
        java.io.DataInputStream(java.io.BufferedInputStream(encrypted.inputStream())).use { dis ->
            java.io.BufferedOutputStream(destination.outputStream()).use { bos ->
                while (true) {
                    val chunkLen = dis.readInt()
                    if (chunkLen < 0) break
                    val ivLen = dis.readUnsignedByte()
                    val iv = ByteArray(ivLen)
                    dis.readFully(iv)
                    val encryptedChunk = ByteArray(chunkLen)
                    dis.readFully(encryptedChunk)
                    val cipher = Cipher.getInstance(TRANSFORMATION)
                    cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
                    val plainChunk = cipher.doFinal(encryptedChunk)
                    bos.write(plainChunk)
                }
            }
        }
    }

    private fun getOrCreateSecretKey(alias: String = KEY_ALIAS): SecretKey {
        val existing = keyStore.getEntry(alias, null) as? KeyStore.SecretKeyEntry
        if (existing != null) return existing.secretKey

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            alias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    private fun encryptBytes(plain: ByteArray): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey(KEY_ALIAS))
        val iv = cipher.iv
        val cipherText = cipher.doFinal(plain)
        val combined = ByteArray(1 + iv.size + cipherText.size)
        combined[0] = iv.size.toByte()
        System.arraycopy(iv, 0, combined, 1, iv.size)
        System.arraycopy(cipherText, 0, combined, 1 + iv.size, cipherText.size)
        return Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    private fun decryptBytes(encoded: String): ByteArray {
        val combined = Base64.decode(encoded, Base64.NO_WRAP)
        val ivLen = combined[0].toInt() and 0xFF
        val iv = combined.copyOfRange(1, 1 + ivLen)
        val cipherText = combined.copyOfRange(1 + ivLen, combined.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(KEY_ALIAS), GCMParameterSpec(128, iv))
        return cipher.doFinal(cipherText)
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "nexacloud_tdlib_session_key"
        private const val VAULT_KEY_ALIAS = "nexacloud_private_vault_key"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
    }
}
