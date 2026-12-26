package de.meinstundenplan.app.data.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

@Entity(
    tableName = "favorites",
    primaryKeys = ["schoolId", "planType", "name"],
    foreignKeys = [ForeignKey(entity = School::class, parentColumns = ["id"], childColumns = ["schoolId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("schoolId")]
)
data class Favorite(
    val schoolId: Long,
    val planType: String,
    val name: String,
    val createdAt: Long = System.currentTimeMillis()
)
