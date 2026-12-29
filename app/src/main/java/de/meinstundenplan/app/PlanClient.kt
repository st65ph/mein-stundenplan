package de.meinstundenplan.app

import android.util.Xml
import de.meinstundenplan.app.data.model.*
import de.meinstundenplan.app.data.cache.PlanCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Credentials
import okhttp3.OkHttpClient
import okhttp3.Request
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

class PlanNotFoundException : Exception("Für diesen Tag wurde kein Plan gefunden.")

class PlanClient(private val cache: PlanCache? = null) {
    suspend fun loadCached(school: School, type: PlanType, date: LocalDate): Pair<TimetableDay, Long>? = withContext(Dispatchers.IO) {
        val cached = cache?.read(school, type, date) ?: return@withContext null
        runCatching { parse(cached.xml, date, type) to cached.savedAt }.getOrNull()
    }
    private val client = OkHttpClient.Builder().followRedirects(false).build()
    suspend fun load(school: School, password: String, type: PlanType, date: LocalDate): TimetableDay = withContext(Dispatchers.IO) {
        require(school.schoolNumber.matches(Regex("[0-9]{1,12}"))) { "Ungültige Schulnummer" }
        require(school.serverSuffix in 0..10) { "Unbekannter Download-Server" }
        val baseUrl = if (school.serverSuffix == 0) "https://www.stundenplan24.de"
                      else "https://z${school.serverSuffix}.stundenplan24.de/schulen"
        val (folder, prefix) = when(type) {
            PlanType.KLASSEN -> "mobil" to "Kl"
            PlanType.LEHRER -> "moble" to "Le"
            PlanType.RAEUME -> "mobra" to "Ra"
        }
        val filename = "Plan$prefix${date.format(DateTimeFormatter.BASIC_ISO_DATE)}.xml"
        val request = Request.Builder().url("$baseUrl/${school.schoolNumber}/$folder/mobdaten/$filename")
            .header("Authorization", Credentials.basic(school.username, password, Charsets.UTF_8)).build()
        client.newCall(request).execute().use { response ->
            when (response.code) {
                404 -> throw PlanNotFoundException()
                401, 403 -> error("Zugang verweigert. Bitte Zugangsdaten und Berechtigung prüfen.")
            }
            if (!response.isSuccessful) error("Server antwortet mit HTTP ${response.code}.")
            val body = response.body ?: error("Leere Serverantwort")
            val xml = body.string()
            val plan = parse(xml, date, type)
            runCatching { cache?.write(school, type, date, xml) }
            plan
        }
    }
    internal fun parse(xml: String, date: LocalDate, type: PlanType): TimetableDay {
        val parser = Xml.newPullParser().apply { setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false); setInput(StringReader(xml)) }
        val classes = linkedMapOf<String, ClassPlan>()
        var name = ""; var lessons = mutableListOf<Lesson>(); var inClass = false; var inLesson = false
        var fields = mutableMapOf<String, String>(); var timestamp: String? = null
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG) when (parser.name) {
                "Kl" -> { inClass = true; name = ""; lessons = mutableListOf() }
                "Std" -> if (inClass) { inLesson = true; fields = mutableMapOf() }
                "Kurz" -> if (inClass && !inLesson) name = parser.nextText()
                "zeitstempel" -> timestamp = parser.nextText()
                "St", "Beginn", "Ende", "Fa", "FaAe", "FaGeaendert", "Le", "LeAe", "LeGeaendert", "Ra", "RaAe", "RaGeaendert", "Nr", "If" -> if (inLesson) { val key = parser.name; fields[key] = parser.nextText() }
            }
            if (event == XmlPullParser.END_TAG) when (parser.name) {
                "Std" -> if (inLesson) {
                    fun flag(vararg keys: String) = keys.any { fields[it]?.let { v -> v.isNotBlank() && v != "0" && v != "false" } == true }
                    fun time(key: String) = fields[key]?.let { runCatching { LocalTime.parse(it) }.getOrNull() }
                    lessons.add(Lesson(period = fields["St"]?.toIntOrNull() ?: 0, startTime = time("Beginn"), endTime = time("Ende"), subject = fields["Fa"], subjectChanged = flag("FaAe", "FaGeaendert"), teacher = fields["Le"], teacherChanged = flag("LeAe", "LeGeaendert"), room = fields["Ra"], roomChanged = flag("RaAe", "RaGeaendert"), courseNumber = fields["Nr"], info = fields["If"], isCancelled = fields["If"]?.contains("entfällt", true) == true || isCancellationMarker(fields["Fa"])))
                    inLesson = false
                }
                "Kl" -> { if (name.isNotBlank()) classes[name] = ClassPlan(name, lessons.toList()); inClass = false }
            }
            event = parser.next()
        }
        require(xml.contains("<VpMobil")) { "Antwort ist kein VpMobil-Plan" }
        return TimetableDay(date = date, timestamp = timestamp, planType = type, classes = classes)
    }
}
