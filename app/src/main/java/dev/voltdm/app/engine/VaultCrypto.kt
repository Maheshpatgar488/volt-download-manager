package dev.voltdm.app.engine

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.CipherInputStream
import javax.crypto.CipherOutputStream
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Hardware/Keystore-backed AES-256-GCM file sealer for Private Vault downloads.
 * Format on disk: [4-byte MAGIC "VLT1"][12-byte IV][GCM ciphertext + 128-bit auth tag].
 */
object VaultCrypto {
    private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
    private const val KEY_ALIAS = "voltdm_vault_aes256_v1"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_TAG_BITS = 128
    private const val IV_BYTES = 12
    private val MAGIC = byteArrayOf(0x56, 0x4C, 0x54, 0x31) // "VLT1"

    fun getOrCreateKeystoreKey(): SecretKey {
        val ks = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        val existing = ks.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(false)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    fun isEncryptedFile(file: File): Boolean {
        if (!file.exists() || file.length() < MAGIC.size + IV_BYTES + 16) return false
        return runCatching {
            FileInputStream(file).use { inp ->
                val header = ByteArray(MAGIC.size)
                if (inp.read(header) != MAGIC.size) return false
                header.contentEquals(MAGIC)
            }
        }.getOrDefault(false)
    }

    fun sealFile(plainFile: File, encryptedFile: File, key: SecretKey) {
        val iv = ByteArray(IV_BYTES).also { SecureRandom().nextBytes(it) }
        val cipher = Cipher.getInstance(TRANSFORMATION).apply {
            init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        }
        encryptedFile.parentFile?.mkdirs()
        FileOutputStream(encryptedFile).use { fos ->
            fos.write(MAGIC)
            fos.write(iv)
            CipherOutputStream(fos, cipher).use { cos ->
                FileInputStream(plainFile).use { fis ->
                    fis.copyTo(cos, bufferSize = 32 * 1024)
                }
            }
        }
    }

    fun sealInPlace(file: File, key: SecretKey = getOrCreateKeystoreKey()): Boolean {
        if (!file.exists() || isEncryptedFile(file)) return isEncryptedFile(file)
        val tempEnc = File(file.parentFile, "${file.name}.vlt.tmp")
        return try {
            sealFile(file, tempEnc, key)
            if (!file.delete() && file.exists()) {
                tempEnc.delete()
                return false
            }
            tempEnc.renameTo(file)
        } catch (t: Throwable) {
            tempEnc.delete()
            throw t
        }
    }

    fun unsealToFile(encryptedFile: File, destPlainFile: File, key: SecretKey = getOrCreateKeystoreKey()) {
        destPlainFile.parentFile?.mkdirs()
        FileInputStream(encryptedFile).use { fis ->
            val header = ByteArray(MAGIC.size)
            val hRead = fis.read(header)
            if (hRead != MAGIC.size || !header.contentEquals(MAGIC)) {
                throw IllegalStateException("File is not VoltDM vault encrypted")
            }
            val iv = ByteArray(IV_BYTES)
            val ivRead = fis.read(iv)
            if (ivRead != IV_BYTES) {
                throw IllegalStateException("Corrupted vault IV header")
            }
            val cipher = Cipher.getInstance(TRANSFORMATION).apply {
                init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            }
            FileOutputStream(destPlainFile).use { fos ->
                CipherInputStream(fis, cipher).use { cis ->
                    cis.copyTo(fos, bufferSize = 32 * 1024)
                }
            }
        }
    }
}
