package de.meinstundenplan.app.data.backup

import org.junit.Assert.*
import org.junit.Test

class BackupCipherTest {
    @Test fun roundTripAndRandomizedEncryption() {
        val data = "Schule und Einstellungen".toByteArray()
        val password = "test password".toCharArray()
        val first = BackupCipher.encrypt(data, password)
        val second = BackupCipher.encrypt(data, password)
        assertFalse(first.contentEquals(second))
        assertArrayEquals(data, BackupCipher.decrypt(first, password))
    }
    @Test fun rejectsWrongPasswordTamperingAndTruncation() {
        val password = "test password".toCharArray()
        val encrypted = BackupCipher.encrypt("private".toByteArray(), password)
        assertThrows(Exception::class.java) { BackupCipher.decrypt(encrypted, "wrong".toCharArray()) }
        encrypted[encrypted.lastIndex] = (encrypted.last().toInt() xor 1).toByte()
        assertThrows(Exception::class.java) { BackupCipher.decrypt(encrypted, password) }
        assertThrows(Exception::class.java) { BackupCipher.decrypt(byteArrayOf(1, 2), password) }
    }
}
