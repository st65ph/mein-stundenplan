package de.meinstundenplan.app.data.backup

import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/** Fixed, versioned authenticated format; parameters are never read from the file. */
internal object BackupCipher {
    private val magic = byteArrayOf(0x4d, 0x53, 0x50, 0x42, 0x01)
    private const val iterations = 310_000
    private const val saltLength = 16
    private const val nonceLength = 12
    private fun key(password: CharArray, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(password, salt, iterations, 256)
        try { return SecretKeySpec(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded, "AES") }
        finally { spec.clearPassword() }
    }
    fun encrypt(data: ByteArray, password: CharArray): ByteArray {
        val random = SecureRandom()
        val salt = ByteArray(saltLength).also(random::nextBytes)
        val nonce = ByteArray(nonceLength).also(random::nextBytes)
        val header = magic + salt + nonce
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key(password, salt), GCMParameterSpec(128, nonce))
        cipher.updateAAD(header)
        return header + cipher.doFinal(data)
    }
    fun decrypt(data: ByteArray, password: CharArray): ByteArray {
        val headerSize = magic.size + saltLength + nonceLength
        require(data.size >= headerSize + 16 && data.copyOfRange(0, magic.size).contentEquals(magic)) { "Unbekanntes Backupformat." }
        val header = data.copyOfRange(0, headerSize)
        val salt = header.copyOfRange(magic.size, magic.size + saltLength)
        val nonce = header.copyOfRange(magic.size + saltLength, headerSize)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(password, salt), GCMParameterSpec(128, nonce))
        cipher.updateAAD(header)
        return cipher.doFinal(data, headerSize, data.size - headerSize)
    }
}
