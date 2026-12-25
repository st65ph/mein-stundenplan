package de.meinstundenplan.app.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.Transaction
import de.meinstundenplan.app.data.model.School
import kotlinx.coroutines.flow.Flow

@Dao
interface SchoolDao {
    @Query("SELECT * FROM schools ORDER BY createdAt ASC")
    fun observeAll(): Flow<List<School>>

    @Query("SELECT * FROM schools ORDER BY createdAt ASC")
    suspend fun getAll(): List<School>

    @Query("SELECT * FROM schools WHERE isActive = 1 LIMIT 1")
    fun observeActive(): Flow<School?>

    @Query("SELECT * FROM schools WHERE isActive = 1 LIMIT 1")
    suspend fun getActive(): School?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(school: School): Long

    @Update
    suspend fun update(school: School)

    @Delete
    suspend fun delete(school: School)

    @Query("UPDATE schools SET isActive = 0")
    suspend fun clearActive()

    @Query("UPDATE schools SET isActive = 1 WHERE id = :id")
    suspend fun setActive(id: Long)

    @Transaction
    suspend fun activate(id: Long) {
        clearActive()
        setActive(id)
    }

    @Query("UPDATE schools SET serverSuffix = :server WHERE id = :id")
    suspend fun setServer(id: Long, server: Int)

    @Query("DELETE FROM schools WHERE id = :id")
    suspend fun deleteById(id: Long)
}
