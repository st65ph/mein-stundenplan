package de.meinstundenplan.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import de.meinstundenplan.app.data.model.Favorite
import kotlinx.coroutines.flow.Flow

@Dao
interface FavoriteDao {
    @Query("SELECT * FROM favorites ORDER BY createdAt ASC, name ASC")
    fun observeAll(): Flow<List<Favorite>>

    @Query("SELECT * FROM favorites WHERE schoolId = :schoolId ORDER BY createdAt ASC, name ASC")
    suspend fun forSchool(schoolId: Long): List<Favorite>

    @Query("SELECT COUNT(*) FROM favorites WHERE schoolId = :schoolId")
    suspend fun count(schoolId: Long): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(favorite: Favorite): Long

    @Query("DELETE FROM favorites WHERE schoolId = :schoolId AND planType = :planType AND name = :name")
    suspend fun remove(schoolId: Long, planType: String, name: String)

    @Transaction
    suspend fun addIfSpace(favorite: Favorite): Boolean {
        if (count(favorite.schoolId) >= 5) return false
        return insert(favorite) != -1L
    }
}
