package de.meinstundenplan.app.ui.plan

import android.content.SharedPreferences
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import de.meinstundenplan.app.data.model.Lesson
import de.meinstundenplan.app.data.model.isCancellationMarker

internal fun subjectColorKey(schoolId: Long, subject: String) = "subject_color_${schoolId}_${Uri.encode(subject.trim())}"
internal fun validSubjectColor(value: String) = value.matches(Regex("#[0-9a-fA-F]{6}"))
internal fun subjectColor(prefs: SharedPreferences, schoolId: Long, lesson: Lesson): Color? {
    val subject = lesson.subject?.trim().orEmpty()
    if (subject.isEmpty() || isCancellationMarker(subject) || lesson.isCancelled || lesson.isChanged) return null
    val value = prefs.getString(subjectColorKey(schoolId, subject), null) ?: return null
    return if (validSubjectColor(value)) Color(android.graphics.Color.parseColor(value)) else null
}
internal fun contrastingText(color: Color) = if (color.luminance() > 0.179f) Color.Black else Color.White

@Composable
fun SubjectColorSettings(subjects: Set<String>, prefs: SharedPreferences, schoolId: Long, onChange: () -> Unit) {
    var subject by remember(schoolId) { mutableStateOf("") }
    var hex by remember(schoolId) { mutableStateOf("#B8E0FF") }
    var menu by remember { mutableStateOf(false) }
    val list = subjects.filter { it.isNotBlank() && !isCancellationMarker(it) }.sorted()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Fachfarben", style = MaterialTheme.typography.titleLarge)
        Text("Farben gelten je Schule für beide Wochenansichten. Änderungen und Ausfälle behalten ihre Hervorhebung.")
        Box {
            OutlinedButton(onClick = { menu = true }, enabled = list.isNotEmpty()) { Text("Fach auswählen ▾") }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                list.forEach { name -> DropdownMenuItem(text = { Text(name) }, onClick = {
                    subject = name; hex = prefs.getString(subjectColorKey(schoolId, name), "#B8E0FF") ?: "#B8E0FF"; menu = false
                }) }
            }
        }
        OutlinedTextField(subject, { subject = it.take(60) }, label = { Text("Fachkürzel") }, singleLine = true)
        OutlinedTextField(hex, { hex = it.take(7) }, label = { Text("Farbe (#RRGGBB)") }, isError = !validSubjectColor(hex), singleLine = true)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(enabled = subject.isNotBlank() && !isCancellationMarker(subject) && validSubjectColor(hex), onClick = {
                prefs.edit().putString(subjectColorKey(schoolId, subject), hex.uppercase()).apply(); onChange()
            }) { Text("Speichern") }
            TextButton(enabled = subject.isNotBlank(), onClick = { prefs.edit().remove(subjectColorKey(schoolId, subject)).apply(); onChange() }) { Text("Zurücksetzen") }
        }
        if (validSubjectColor(hex)) {
            val color = Color(android.graphics.Color.parseColor(hex))
            Card(colors = CardDefaults.cardColors(containerColor = color, contentColor = contrastingText(color))) { Text(subject.ifBlank { "Vorschau" }, Modifier.padding(16.dp)) }
        }
    }
}
