package de.meinstundenplan.app.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Eine verwaltete Schule mit Zugangsdaten.
 * Passwort wird verschlüsselt gespeichert (siehe SecurePreferences).
 */
@Entity(tableName = "schools")
data class School(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,              // Anzeigename, z. B. "Gymnasium Musterstadt"
    val schoolNumber: String,      // z. B. "10979443"
    val username: String,          // z. B. "schueler"
    val serverSuffix: Int = 2,     // Download-Server Zusatz (1, 2, ...)
    val isActive: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val lastSyncAt: Long? = null,
    val lastSyncSuccess: Boolean? = null
) {
    val displayName: String
        get() = if (name.isNotBlank()) name else "Schule $schoolNumber"
}
