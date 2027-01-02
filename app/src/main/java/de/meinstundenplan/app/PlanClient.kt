package de.meinstundenplan.app

import android.util.Xml
import de.meinstundenplan.app.data.model.*
import de.meinstundenplan.app.data.cache.PlanCache
import de.meinstundenplan.app.data.network.readLimited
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
import java.util.concurrent.TimeUnit

class PlanNotFoundException : Exception("Für diesen Tag wurde kein Plan gefunden.")

class PlanClient(private val cache: PlanCache? = null) {
    suspend fun loadCached(school: School, type: PlanType, date: LocalDate): Pair<TimetableDay, Long>? = withContext(Dispatchers.IO) {
        val cached = cache?.read(school, type, date) ?: return@withContext null
        runCatching { parse(cached.xml, date, type) to cached.savedAt }.getOrNull()
    }
    private val client = OkHttpClient.Builder().followRedirects(false).followSslRedirects(false).callTimeout(30, TimeUnit.SECONDS).build()
    suspend fun load(school: School, password: String, type: PlanType, date: LocalDate): TimetableDay = withContext(Dispatchers.IO) {
        val (folder, prefix) = when(type) {
            PlanType.KLASSEN -> "mobil" to "Kl"
            PlanType.LEHRER -> "moble" to "Le"
            PlanType.RAEUME -> "mobra" to "Ra"
        }
        val filename = "Plan$prefix${date.format(DateTimeFormatter.BASIC_ISO_DATE)}.xml"
        val xml = fetch(school, password, "$folder/mobdaten/$filename")
        val plan = parse(xml, date, type)
        runCatching { cache?.write(school, type, date, xml) }
        plan
    }

    suspend fun loadCatalog(school: School, password: String): TimetableDay = withContext(Dispatchers.IO) {
        val xml = fetch(school, password, "mobil/mobdaten/Klassen.xml")
        // This undated file supplies selection metadata, never the plan for a specific day.
        val plan = parse(xml, LocalDate.now(), PlanType.KLASSEN)
        require(plan.classes.isNotEmpty()) { "Klassenliste ist leer." }
        runCatching { cache?.writeCatalog(school, xml) }
        plan
    }

    suspend fun loadCachedCatalog(school: School): Pair<TimetableDay, Long>? = withContext(Dispatchers.IO) {
        val saved = cache?.readCatalog(school) ?: return@withContext null
        runCatching { parse(saved.xml, LocalDate.now(), PlanType.KLASSEN) to saved.savedAt }.getOrNull()
    }

    private fun fetch(school: School, password: String, path: String): String {
        require(school.schoolNumber.matches(Regex("[0-9]{1,12}"))) { "Ungültige Schulnummer" }
        require(school.serverSuffix in 0..10) { "Unbekannter Download-Server" }
        val baseUrl = if (school.serverSuffix == 0) "https://www.stundenplan24.de" else "https://z${school.serverSuffix}.stundenplan24.de/schulen"
        val request = Request.Builder().url("$baseUrl/${school.schoolNumber}/$path")
            .header("Authorization", Credentials.basic(school.username, password, Charsets.UTF_8)).build()
        return client.newCall(request).execute().use { response ->
            when (response.code) {
                404 -> throw PlanNotFoundException()
                401, 403 -> error("Zugang verweigert. Bitte Zugangsdaten und Berechtigung prüfen.")
            }
            if (!response.isSuccessful) error("Server antwortet mit HTTP ${response.code}.")
            (response.body ?: error("Leere Serverantwort")).readLimited(2_000_000)
        }
    }
    internal fun parse(xml: String, date: LocalDate, type: PlanType): TimetableDay {
        return parseXml(Xml.newPullParser(), xml, date, type)
    }
    internal fun parseXml(parser: XmlPullParser, xml: String, date: LocalDate, type: PlanType): TimetableDay {
        // No DTDs are required by VpMobil; rejecting them prevents entity expansion.
        require(!xml.contains("<!DOCTYPE", ignoreCase = true)) { "DTD in Planantwort nicht erlaubt." }
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(StringReader(xml))
        val classes = linkedMapOf<String, ClassPlan>()
        var name = ""; var lessons = mutableListOf<Lesson>(); var courses = mutableListOf<Course>(); var inClass = false; var inLesson = false
        var fields = mutableMapOf<String, String>(); var timestamp: String? = null; var weekCode: String? = null
        var inHeader = false
        var event = parser.eventType
        var rootSeen = false
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG && !rootSeen) {
                require(parser.name == "VpMobil") { "Antwort ist kein VpMobil-Plan" }
                rootSeen = true
            }
            if (event == XmlPullParser.START_TAG) when (parser.name) {
                "Kopf" -> if (parser.depth == 2) inHeader = true
                "woche" -> if (inHeader && parser.depth == 3) weekCode = parser.nextText().trim().takeIf { it.isNotEmpty() && it.length <= 40 }
                "Kl" -> { inClass = true; name = ""; lessons = mutableListOf(); courses = mutableListOf() }
                "Std" -> if (inClass) { inLesson = true; fields = mutableMapOf() }
                "Kurz" -> if (inClass && !inLesson) name = parser.nextText()
                "zeitstempel" -> timestamp = parser.nextText()
                "UeNr" -> if (inClass && !inLesson) {
                    val teacher = parser.getAttributeValue(null, "UeLe")
                    val group = parser.getAttributeValue(null, "UeGr")
                    val subject = parser.getAttributeValue(null, "UeFa")
                    val number = parser.nextText()
                    courses.add(Course(number = number, teacher = teacher, group = group, subject = subject))
                }
                "St", "Beginn", "Ende", "Fa", "FaAe", "FaGeaendert", "Le", "LeAe", "LeGeaendert", "Ra", "RaAe", "RaGeaendert", "Nr", "If" -> if (inLesson) {
                    val key = parser.name
                    val changeAttribute = when (key) { "Fa" -> "FaAe"; "Le" -> "LeAe"; "Ra" -> "RaAe"; else -> null }
                    if (changeAttribute != null && parser.getAttributeValue(null, changeAttribute) != null) fields[changeAttribute] = "1"
                    fields[key] = parser.nextText()
                }
            }
            if (event == XmlPullParser.END_TAG) when (parser.name) {
                "Kopf" -> if (parser.depth == 2) inHeader = false
                "Std" -> if (inLesson) {
                    fun flag(vararg keys: String) = keys.any { fields[it]?.let { v -> v.isNotBlank() && v != "0" && v != "false" } == true }
                    fun time(key: String) = fields[key]?.let { runCatching { LocalTime.parse(it) }.getOrNull() }
                    lessons.add(Lesson(period = fields["St"]?.toIntOrNull() ?: 0, startTime = time("Beginn"), endTime = time("Ende"), subject = fields["Fa"], subjectChanged = flag("FaAe", "FaGeaendert"), teacher = fields["Le"], teacherChanged = flag("LeAe", "LeGeaendert"), room = fields["Ra"], roomChanged = flag("RaAe", "RaGeaendert"), courseNumber = fields["Nr"], info = fields["If"], isCancelled = fields["If"]?.contains("entfällt", true) == true || isCancellationMarker(fields["Fa"])))
                    inLesson = false
                }
                "Kl" -> { if (name.isNotBlank()) classes[name] = ClassPlan(name, lessons.toList(), courses.toList()); inClass = false }
            }
            event = parser.next()
        }
        require(rootSeen) { "Antwort ist kein VpMobil-Plan" }
        return TimetableDay(date = date, timestamp = timestamp, planType = type, classes = classes, weekCode = weekCode)
    }
}
