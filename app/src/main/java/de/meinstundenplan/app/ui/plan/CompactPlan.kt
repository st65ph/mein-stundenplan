package de.meinstundenplan.app.ui.plan

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.meinstundenplan.app.data.model.Lesson
import de.meinstundenplan.app.data.holidays.SchoolHoliday
import java.time.format.DateTimeFormatter
import java.util.Locale

// Keep all five school days visible on typical phones, but allow horizontal
// scrolling rather than squeezing text below a usable width on narrow screens.
internal fun compactDayWidth(availableDp: Float, timeColumnDp: Float = 40f, dayCount: Int = 5): Float =
    maxOf(58f, (availableDp - timeColumnDp) / dayCount.coerceAtLeast(1))

@Composable
private fun LessonDetails(lesson: Lesson, onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("${lesson.period}. Stunde") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Fach: ${lesson.subject?.takeIf { it.isNotBlank() } ?: "–"}")
                if (lesson.timeRange.isNotEmpty()) Text("Zeit: ${lesson.timeRange}")
                lesson.teacher?.takeIf { it.isNotBlank() }?.let { Text("Lehrer: $it") }
                lesson.room?.takeIf { it.isNotBlank() }?.let { Text("Raum: $it") }
                lesson.courseNumber?.takeIf { it.isNotBlank() }?.let { Text("Kurs: $it") }
                lesson.info?.takeIf { it.isNotBlank() }?.let { Text("Info: $it") }
                if (lesson.isChanged || lesson.isCancelled) Text("Änderung", color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Schließen") } }
    )
}

@Composable
fun CompactDayList(lessons: List<Lesson>, modifier: Modifier = Modifier) {
    var details by remember { mutableStateOf<Lesson?>(null) }
    if (lessons.isEmpty()) {
        Text("Keine Stunden für diese Auswahl.", style = MaterialTheme.typography.bodySmall)
    } else {
        LazyColumn(modifier, verticalArrangement = Arrangement.spacedBy(3.dp)) {
            items(lessons) { lesson ->
                Card(
                    modifier = Modifier.fillMaxWidth().clickable { details = lesson },
                    colors = CardDefaults.cardColors(containerColor = if (lesson.isChanged || lesson.isCancelled) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Row(Modifier.fillMaxWidth().heightIn(min = 40.dp).padding(horizontal = 8.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("${lesson.period}.", fontWeight = FontWeight.Bold)
                        Text(lesson.subject?.takeIf { it.isNotBlank() } ?: "–", modifier = Modifier.weight(0.8f), maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Bold)
                        Text(listOfNotNull(lesson.teacher?.takeIf { it.isNotBlank() }, lesson.room?.takeIf { it.isNotBlank() }, lesson.timeRange.takeIf { it.isNotEmpty() }).joinToString(" · "), modifier = Modifier.weight(1.2f), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall)
                        if (!lesson.info.isNullOrBlank() || lesson.isChanged || lesson.isCancelled) Text("ⓘ", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
    details?.let { LessonDetails(it) { details = null } }
}

@Composable
fun CompactWeekGrid(days: List<WeekDayResult>, selected: String, modifier: Modifier = Modifier, holidays: List<SchoolHoliday> = emptyList()) {
    var details by remember { mutableStateOf<Lesson?>(null) }
    var errorDetails by remember { mutableStateOf<String?>(null) }
    val periods = periodsFor(days, selected)
    val header = DateTimeFormatter.ofPattern("EE\ndd.MM.", Locale.GERMAN)
    BoxWithConstraints(modifier) {
        val timeWidth = 40.dp
        val dayWidth = compactDayWidth(maxWidth.value, timeWidth.value, days.size).dp
        val gridWidth = timeWidth + dayWidth * days.size
        Column(Modifier.fillMaxSize().horizontalScroll(rememberScrollState())) {
            Column(Modifier.width(gridWidth).fillMaxHeight()) {
                Row(Modifier.height(IntrinsicSize.Min)) {
                    Box(Modifier.width(timeWidth).fillMaxHeight())
                    days.forEach { day ->
                        Card(Modifier.width(dayWidth).fillMaxHeight().heightIn(min = 50.dp).padding(1.dp).then(if (day.error != null) Modifier.clickable { errorDetails = "${day.date}: ${day.error}" } else Modifier), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)) {
                            Column(Modifier.padding(3.dp)) {
                                Text(day.date.format(header), fontSize = 11.sp, lineHeight = 13.sp, fontWeight = FontWeight.Bold, maxLines = 2)
                                holidays.filter { it.contains(day.date) }.forEach { Text(it.name, fontSize = 10.sp, lineHeight = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                                if (day.error != null) Text(if (day.error.startsWith("Kein Plan gefunden")) "Kein Plan" else "Fehler ⓘ", color = if (day.error.startsWith("Kein Plan gefunden")) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.error, fontSize = 10.sp, lineHeight = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                else if (day.plan != null && selected.isNotEmpty() && selected !in day.plan.classes) Text("Kein Eintrag", fontSize = 10.sp, lineHeight = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
                if (periods.isEmpty()) {
                    Text("Keine Stunden für die Auswahl in dieser Woche verfügbar.", modifier = Modifier.padding(8.dp), style = MaterialTheme.typography.bodySmall)
                } else LazyColumn(Modifier.weight(1f)) {
                    items(periods, key = { it }) { period ->
                        val first = days.asSequence().mapNotNull { it.plan?.classes?.get(selected)?.lessons?.firstOrNull { lesson -> lesson.period == period } }.firstOrNull()
                        Row(Modifier.height(IntrinsicSize.Min)) {
                            Column(Modifier.width(timeWidth).fillMaxHeight().padding(2.dp)) {
                                Text("$period.", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                first?.startTime?.let { Text(it.toString(), fontSize = 9.sp, lineHeight = 11.sp, maxLines = 1) }
                                first?.endTime?.let { Text(it.toString(), fontSize = 9.sp, lineHeight = 11.sp, maxLines = 1) }
                            }
                            days.forEach { day ->
                                val lessons = day.plan?.classes?.get(selected)?.lessons.orEmpty().filter { it.period == period }
                                Column(Modifier.width(dayWidth).fillMaxHeight().heightIn(min = 48.dp).padding(1.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    lessons.forEach { lesson ->
                                        Card(modifier = Modifier.fillMaxWidth().clickable { details = lesson }, colors = CardDefaults.cardColors(containerColor = if (lesson.isChanged || lesson.isCancelled) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceVariant)) {
                                            Column(Modifier.padding(horizontal = 3.dp, vertical = 2.dp)) {
                                                Text(lesson.subject?.takeIf { it.isNotBlank() } ?: "–", fontWeight = FontWeight.Bold, fontSize = 11.sp, lineHeight = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                lesson.teacher?.takeIf { it.isNotBlank() }?.let { Text(it, fontSize = 10.sp, lineHeight = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                                                lesson.room?.takeIf { it.isNotBlank() }?.let { Text(it, fontSize = 10.sp, lineHeight = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                                                if (!lesson.info.isNullOrBlank()) Text("ⓘ", fontSize = 10.sp, lineHeight = 12.sp)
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
    }
    details?.let { LessonDetails(it) { details = null } }
    errorDetails?.let { error -> AlertDialog(onDismissRequest = { errorDetails = null }, title = { Text("Plan nicht verfügbar") }, text = { Text(error) }, confirmButton = { TextButton(onClick = { errorDetails = null }) { Text("Schließen") } }) }
}
