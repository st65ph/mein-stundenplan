package de.meinstundenplan.app.ui.plan

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.meinstundenplan.app.data.model.TimetableDay
import de.meinstundenplan.app.data.model.Lesson
import java.time.DayOfWeek
import java.time.LocalDate
import de.meinstundenplan.app.data.holidays.SchoolHoliday
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

data class WeekDayResult(val date: LocalDate, val plan: TimetableDay? = null, val error: String? = null, val cachedAt: Long? = null)

internal fun cacheDetails(day: WeekDayResult): String? = day.cachedAt?.let { timestamp ->
    val stamp = java.time.Instant.ofEpochMilli(timestamp).atZone(java.time.ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm"))
    "Gespeicherter Plan vom $stamp Uhr. Er kann veraltet sein." + (day.error?.let { " Aktueller Abruf: $it" } ?: " Aktueller Plan wird geladen.")
}

internal fun schoolWeek(date: LocalDate): List<LocalDate> {
    val monday = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    return (0L..4L).map { monday.plusDays(it) }
}

internal fun periodsFor(days: List<WeekDayResult>, selected: String): List<Int> =
    days.flatMap { it.plan?.classes?.get(selected)?.lessons.orEmpty() }
        .map { it.period }.distinct().sorted()

@Composable
fun WeekGrid(days: List<WeekDayResult>, selected: String, modifier: Modifier = Modifier, holidays: List<SchoolHoliday> = emptyList(), colorForLesson: (Lesson) -> Color? = { null }, onPreviousWeek: () -> Unit = {}, onNextWeek: () -> Unit = {}) {
    var errorDetails by remember { mutableStateOf<String?>(null) }
    val columnWidth = 138.dp
    val timeWidth = 55.dp
    val width = timeWidth + columnWidth * days.size
    val header = DateTimeFormatter.ofPattern("EEE\ndd.MM.", Locale.GERMAN)
    val periods = periodsFor(days, selected)
    val scrollState = rememberScrollState()
    Column(modifier.weekSwipeNavigation(scrollState, onPreviousWeek, onNextWeek).horizontalScroll(scrollState)) {
        Column(Modifier.width(width).fillMaxHeight()) {
            Row {
                Box(Modifier.width(timeWidth).height(98.dp))
                days.forEach { day ->
                    val detail = cacheDetails(day) ?: day.error
                    Card(Modifier.width(columnWidth).height(98.dp).padding(2.dp).then(if (detail != null) Modifier.clickable { errorDetails = "${day.date}: $detail" } else Modifier)) {
                        Column(Modifier.padding(6.dp)) {
                            Text(day.date.format(header), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            if (day.cachedAt != null) Text("Gespeichert ⓘ", style = MaterialTheme.typography.labelSmall, maxLines = 2)
                            else if (day.error != null) Text(day.error, style = MaterialTheme.typography.labelSmall, maxLines = 2, color = MaterialTheme.colorScheme.error)
                            else if (day.plan != null && selected.isNotEmpty() && selected !in day.plan.classes) Text("Kein Eintrag", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
            HolidayBlocks(days, holidays, timeWidth, columnWidth)
            if (periods.isEmpty()) {
                Text("Keine Stunden für die Auswahl in dieser Woche verfügbar.", modifier = Modifier.padding(12.dp))
            } else LazyColumn(Modifier.weight(1f)) {
                items(periods, key = { it }) { period ->
                    val first = days.asSequence().mapNotNull { it.plan?.classes?.get(selected)?.lessons?.firstOrNull { lesson -> lesson.period == period } }.firstOrNull()
                    Row(Modifier.height(IntrinsicSize.Min)) {
                        Column(Modifier.width(timeWidth).fillMaxHeight().padding(3.dp)) {
                            Text("$period.", fontWeight = FontWeight.Bold)
                            first?.startTime?.let { Text(it.toString(), style = MaterialTheme.typography.labelSmall) }
                            first?.endTime?.let { Text(it.toString(), style = MaterialTheme.typography.labelSmall) }
                        }
                        days.forEach { day ->
                            val lessons = day.plan?.classes?.get(selected)?.lessons.orEmpty().filter { it.period == period }
                            Column(Modifier.width(columnWidth).fillMaxHeight().heightIn(min = 90.dp).padding(2.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                lessons.forEach { lesson ->
                                    Card(colors = CardDefaults.cardColors(containerColor = colorForLesson(lesson) ?: if (lesson.isChanged || lesson.isCancelled) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceVariant, contentColor = colorForLesson(lesson)?.let(::contrastingText) ?: if (lesson.isChanged || lesson.isCancelled) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurfaceVariant), modifier = Modifier.fillMaxWidth()) {
                                        Column(Modifier.padding(7.dp)) {
                                            Text(lesson.displaySubject, fontWeight = FontWeight.Bold)
                                            lesson.teacher?.takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                                            lesson.room?.takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                                            lesson.info?.takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.labelSmall) }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    errorDetails?.let { error -> AlertDialog(onDismissRequest = { errorDetails = null }, title = { Text("Plan nicht verfügbar") }, text = { Text(error) }, confirmButton = { TextButton(onClick = { errorDetails = null }) { Text("Schließen") } }) }

}
