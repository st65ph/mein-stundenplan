package de.meinstundenplan.app.data.holidays

import android.content.Context
import android.content.SharedPreferences
import de.meinstundenplan.app.data.network.readLimited
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.time.LocalDate
import java.util.concurrent.TimeUnit

val germanStates = linkedMapOf(
    "BW" to "Baden-Württemberg", "BY" to "Bayern", "BE" to "Berlin", "BB" to "Brandenburg",
    "HB" to "Bremen", "HH" to "Hamburg", "HE" to "Hessen", "MV" to "Mecklenburg-Vorpommern",
    "NI" to "Niedersachsen", "NW" to "Nordrhein-Westfalen", "RP" to "Rheinland-Pfalz", "SL" to "Saarland",
    "SN" to "Sachsen", "ST" to "Sachsen-Anhalt", "SH" to "Schleswig-Holstein", "TH" to "Thüringen"
)

data class SchoolHoliday(val name: String, val start: LocalDate, val endExclusive: LocalDate) {
    fun contains(day: LocalDate) = !day.isBefore(start) && day.isBefore(endExclusive)
}

data class HolidayLoadResult(val holidays: List<SchoolHoliday>, val unavailableYears: Set<Int>, val cachedYears: Set<Int> = emptySet())

// schulferien-api.de documents start and end as German calendar dates; end is inclusive.
// Its UTC-looking suffixes are placeholders and must not be converted to Berlin time.
internal fun holidayCalendarDate(value: String): LocalDate = LocalDate.parse(value.take(10))
internal fun holidayFromApi(name: String, start: String, end: String): SchoolHoliday {
    val first = holidayCalendarDate(start)
    val last = holidayCalendarDate(end)
    require(!last.isBefore(first)) { "Ungültiger Ferienzeitraum" }
    return SchoolHoliday(name.replaceFirstChar { it.titlecase() }, first, last.plusDays(1))
}

internal suspend fun loadHolidayYears(years: Set<Int>, loadYear: suspend (Int) -> List<SchoolHoliday>): HolidayLoadResult {
    val holidays = mutableListOf<SchoolHoliday>()
    val unavailable = mutableSetOf<Int>()
    for (year in years.sorted()) {
        try { holidays += loadYear(year) }
        catch (e: CancellationException) { throw e }
        catch (_: Exception) { unavailable += year }
    }
    return HolidayLoadResult(holidays.distinct(), unavailable)
}

internal fun parseHolidayResponse(raw: String): List<SchoolHoliday> {
    val array = JSONArray(raw)
    return (0 until array.length()).map { i ->
        val item = array.getJSONObject(i)
        holidayFromApi(item.optString("name_cp").ifBlank { item.getString("name") }, item.getString("start"), item.getString("end"))
    }
}

object HolidayClient {
    private val client = OkHttpClient.Builder().followRedirects(false).followSslRedirects(false).callTimeout(30, TimeUnit.SECONDS).build()
    @Volatile private var saved: SharedPreferences? = null
    fun initialize(context: Context) { saved = context.applicationContext.getSharedPreferences("offline_holidays", Context.MODE_PRIVATE) }
    suspend fun load(state: String, years: Set<Int>): HolidayLoadResult = withContext(Dispatchers.IO) {
        require(state in germanStates)
        val cachedYears = mutableSetOf<Int>()
        val result = loadHolidayYears(years) { year ->
            val key = "$state:$year"
            try {
                val request = Request.Builder().url("https://schulferien-api.de/api/v2/$year/$state").build()
                client.newCall(request).execute().use { response ->
                    check(response.isSuccessful) { "Ferienserver: HTTP ${response.code}" }
                    val raw = response.body?.readLimited(1_000_000) ?: error("Leere Ferienantwort")
                    val parsed = parseHolidayResponse(raw)
                    saved?.edit()?.putString(key, raw)?.apply()
                    parsed
                }
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                val raw = saved?.getString(key, null) ?: throw e
                val parsed = parseHolidayResponse(raw)
                cachedYears += year
                parsed
            }
        }
        result.copy(cachedYears = cachedYears)
    }
}
