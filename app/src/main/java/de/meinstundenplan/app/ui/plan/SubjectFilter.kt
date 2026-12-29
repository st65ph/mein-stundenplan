package de.meinstundenplan.app.ui.plan

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.meinstundenplan.app.data.model.Lesson
import de.meinstundenplan.app.data.model.TimetableDay
import de.meinstundenplan.app.data.model.PlanType
import de.meinstundenplan.app.data.model.isCancellationMarker
import android.net.Uri

internal fun subjectFilterPreferenceKey(schoolId: Long, type: PlanType, selection: String): String =
    "subjects_${schoolId}_${type.name}_${Uri.encode(selection)}"

// Empty subjects use a separate key; newly encountered subjects are visible by default.
internal fun subjectKey(lesson: Lesson): String = lesson.subject?.trim().orEmpty()
internal fun availableSubjects(days: List<WeekDayResult>, selected: String, catalog: TimetableDay? = null): Set<String> {
    val plans = days.mapNotNull { it.plan } + listOfNotNull(catalog)
    val classPlans = plans.mapNotNull { it.classes[selected] }
    val lessonSubjects = classPlans.flatMap { it.lessons }.filterNot { isCancellationMarker(it.subject) }.map(::subjectKey)
    val courseSubjects = classPlans.flatMap { it.courses }.mapNotNull { it.subject?.trim()?.takeIf { name -> name.isNotEmpty() && !isCancellationMarker(name) } }
    return (lessonSubjects + courseSubjects).toSet()
}

internal fun filterSubjects(days: List<WeekDayResult>, selected: String, hidden: Set<String>): List<WeekDayResult> =
    days.map { day ->
        val plan = day.plan
        val selectedPlan = plan?.classes?.get(selected)
        if (plan == null || selectedPlan == null) day
        else day.copy(plan = plan.copy(classes = plan.classes + (selected to selectedPlan.copy(lessons = selectedPlan.lessons.filter { isCancellationMarker(it.subject) || subjectKey(it) !in hidden }))))
    }

@Composable
fun SubjectFilterDialog(subjects: Set<String>, hidden: Set<String>, onChange: (Set<String>) -> Unit, onDismiss: () -> Unit) {
    val all = (subjects + hidden).filterNot { isCancellationMarker(it) }.sortedWith(compareBy<String> { it.isNotEmpty() }.thenBy { it.lowercase() })
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Fächer auswählen") },
        text = {
            Column {
                Text("Auswahl gilt für diesen Plan. Neue Fächer werden zunächst angezeigt.", style = MaterialTheme.typography.bodySmall)
                if (all.isEmpty()) Text("Für diese Auswahl sind keine Fächer verfügbar.")
                LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    items(all, key = { it }) { subject ->
                        val checked = subject !in hidden
                        Row(Modifier.fillMaxWidth().clickable { onChange(if (checked) hidden + subject else hidden - subject) }, verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = checked, onCheckedChange = { show -> onChange(if (show) hidden - subject else hidden + subject) })
                            Text(subject.ifEmpty { "Ohne Fachangabe" }, modifier = Modifier.padding(start = 4.dp))
                        }
                    }
                }
                if (hidden.isNotEmpty()) TextButton(onClick = { onChange(emptySet()) }) { Text("Alle anzeigen") }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Fertig") } }
    )
}
