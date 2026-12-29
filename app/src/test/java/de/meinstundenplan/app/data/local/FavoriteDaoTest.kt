package de.meinstundenplan.app.data.local

import de.meinstundenplan.app.data.model.Favorite
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FavoriteDaoTest {
    private class FakeFavorites : FavoriteDao {
        val rows = mutableListOf<Favorite>()
        override fun observeAll(): Flow<List<Favorite>> = MutableStateFlow(emptyList())
        override suspend fun forSchool(schoolId: Long): List<Favorite> = rows.filter { it.schoolId == schoolId }
        override suspend fun count(schoolId: Long): Int = rows.count { it.schoolId == schoolId }
        override suspend fun insert(favorite: Favorite): Long {
            if (rows.any { it.schoolId == favorite.schoolId && it.planType == favorite.planType && it.name == favorite.name }) return -1
            rows.add(favorite)
            return rows.size.toLong()
        }
        override suspend fun remove(schoolId: Long, planType: String, name: String) {
            rows.removeAll { it.schoolId == schoolId && it.planType == planType && it.name == name }
        }
    }

    @Test fun limitIsPerSchoolAndRemovalAllowsAnotherFavorite() = runBlocking {
        val dao = FakeFavorites()
        repeat(5) { assertTrue(dao.addIfSpace(Favorite(1, "KLASSEN", "K$it"))) }
        assertFalse(dao.addIfSpace(Favorite(1, "LEHRER", "ABC")))
        assertTrue(dao.addIfSpace(Favorite(2, "KLASSEN", "K0")))
        assertFalse(dao.addIfSpace(Favorite(2, "KLASSEN", "K0")))
        dao.remove(1, "KLASSEN", "K0")
        assertTrue(dao.addIfSpace(Favorite(1, "LEHRER", "ABC")))
    }
}
