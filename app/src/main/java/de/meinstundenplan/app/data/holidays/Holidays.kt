package de.meinstundenplan.app.data.holidays

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZoneOffset

val germanStates = linkedMapOf(
    "BW" to "Baden-Württemberg", "BY" to "Bayern", "BE" to "Berlin", "BB" to "Brandenburg",
    "HB" to "Bremen", "HH" to "Hamburg", "HE" to "Hessen", "MV" to "Mecklenburg-Vorpommern",
    "NI" to "Niedersachsen", "NW" to "Nordrhein-Westfalen", "RP" to "Rheinland-Pfalz", "SL" to "Saarland",
    "SN" to "Sachsen", "ST" to "Sachsen-Anhalt", "SH" to "Schleswig-Holstein", "TH" to "Thüringen"
)

data class SchoolHoliday(val name: String, val start: LocalDate, val endExclusive: LocalDate) {
    fun contains(day: LocalDate) = !day.isBefore(start) && day.isBefore(endExclusive)
}

// The service documents timestamps in UTC, sometimes without a UTC suffix.
internal fun holidayDate(value: String): LocalDate {
    if (value.length == 10) return LocalDate.parse(value)
    val instant = try { OffsetDateTime.parse(value).toInstant() }
        catch (_: java.time.format.DateTimeParseException) { LocalDateTime.parse(value).toInstant(ZoneOffset.UTC) }
    return instant.atZone(ZoneId.of("Europe/Berlin")).toLocalDate()
}

object HolidayClient {
    private val client = OkHttpClient()
    private val cache = java.util.concurrent.ConcurrentHashMap<Pair<String, Int>, List<SchoolHoliday>>()
    suspend fun load(state: String, years: Set<Int>): List<SchoolHoliday> = withContext(Dispatchers.IO) {
        require(state in germanStates)
        years.sorted().flatMap { year ->
            cache[state to year]?.let { return@flatMap it }
            val request = Request.Builder().url("https://ferien-api.de/api/v1/holidays/$state/$year").build()
            val result = client.newCall(request).execute().use { response ->
                check(response.isSuccessful) { "Ferienserver: HTTP ${response.code}" }
                val array = JSONArray(response.body?.string() ?: error("Leere Ferienantwort"))
                (0 until array.length()).map { i ->
                    val item = array.getJSONObject(i)
                    SchoolHoliday(item.getString("name").replaceFirstChar { it.titlecase() }, holidayDate(item.getString("start")), holidayDate(item.getString("end")))
                }
            }
            cache[state to year] = result
            result
        }.distinct()
    }
}
