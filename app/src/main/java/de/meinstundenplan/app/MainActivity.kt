package de.meinstundenplan.app

import android.os.Bundle
import android.content.Intent
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import de.meinstundenplan.app.data.local.AppDatabase
import de.meinstundenplan.app.data.model.*
import kotlinx.coroutines.launch
import java.time.LocalDate

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val dao = AppDatabase.getInstance(this).schoolDao()
        val secret = androidx.security.crypto.EncryptedSharedPreferences.create(this, "credentials", androidx.security.crypto.MasterKey.Builder(this).setKeyScheme(androidx.security.crypto.MasterKey.KeyScheme.AES256_GCM).build(), androidx.security.crypto.EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV, androidx.security.crypto.EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM)
        setContent {
            val colors = if (android.os.Build.VERSION.SDK_INT >= 31) dynamicLightColorScheme(this) else lightColorScheme()
            MaterialTheme(colorScheme = colors) {
                val schools by dao.observeAll().collectAsState(initial = emptyList())
                var page by remember { mutableStateOf(0) }
                var add by remember { mutableStateOf(false) }
                var schoolName by remember { mutableStateOf("") }; var number by remember { mutableStateOf("") }; var username by remember { mutableStateOf("schueler") }; var password by remember { mutableStateOf("") }
                var date by remember { mutableStateOf(LocalDate.now()) }; var type by remember { mutableStateOf(PlanType.KLASSEN) }
                var plan by remember { mutableStateOf<TimetableDay?>(null) }; var selection by remember { mutableStateOf("") }; var message by remember { mutableStateOf("") }; var loading by remember { mutableStateOf(false) }
                val active = schools.firstOrNull { it.isActive } ?: schools.firstOrNull()
                val scope = rememberCoroutineScope()
                LaunchedEffect(active?.id, date, type) {
                    plan = null; selection = ""; message = ""
                    if (active != null) {
                        loading = true
                        runCatching { PlanClient().load(active, secret.getString(active.id.toString(), "") ?: "", type, date) }.onSuccess { plan = it; selection = it.classes.keys.firstOrNull() ?: "" }.onFailure { message = it.message ?: "Abruf fehlgeschlagen" }
                        loading = false
                    }
                }
                Scaffold(bottomBar = { NavigationBar { listOf("Plan", "Schulen", "Update").forEachIndexed { index, label -> NavigationBarItem(selected = page == index, onClick = { page = index }, icon = { Text(listOf("▦", "⌂", "↓")[index]) }, label = { Text(label) }) } } }) { padding ->
                    Column(Modifier.padding(padding).fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        when(page) {
                            0 -> {
                                Text("Dein Stundenplan", style = MaterialTheme.typography.headlineMedium)
                                Text(active?.displayName ?: "Füge zuerst eine Schule hinzu.", style = MaterialTheme.typography.bodyLarge)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { PlanType.entries.forEach { t -> FilterChip(selected = type == t, onClick = { type = t }, label = { Text(when(t) { PlanType.KLASSEN -> "Klassen"; PlanType.LEHRER -> "Lehrer"; PlanType.RAEUME -> "Räume" }) }) } }
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { OutlinedButton(onClick = { date = date.minusDays(1) }) { Text("‹") }; Text(date.toString(), modifier = Modifier.padding(top = 12.dp)); OutlinedButton(onClick = { date = date.plusDays(1) }) { Text("›") } }
                                if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
                                if (message.isNotBlank()) Text(message, color = MaterialTheme.colorScheme.error)
                                if (plan != null) {
                                    var expanded by remember { mutableStateOf(false) }
                                    Box { OutlinedButton(onClick = { expanded = true }) { Text(selection.ifEmpty { "Keine Einträge" }) }; DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) { plan!!.classes.keys.sorted().forEach { key -> DropdownMenuItem(text = { Text(key) }, onClick = { selection = key; expanded = false }) } } }
                                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) { items(plan!!.classes[selection]?.lessons ?: emptyList()) { lesson -> Card(colors = CardDefaults.cardColors(containerColor = if (lesson.isChanged) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceVariant)) { Column(Modifier.fillMaxWidth().padding(16.dp)) { Text("${lesson.period}. Stunde   ${lesson.subject.orEmpty()}", style = MaterialTheme.typography.titleMedium); Text(listOfNotNull(lesson.timeRange.takeIf { it.isNotEmpty() }, lesson.teacher, lesson.room).joinToString(" · ")); lesson.info?.takeIf { it.isNotBlank() }?.let { Text(it) } } } } }
                                }
                            }
                            1 -> {
                                Text("Meine Schulen", style = MaterialTheme.typography.headlineMedium)
                                schools.forEach { school -> Card { Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) { Column { Text(school.displayName); Text(school.schoolNumber) }; TextButton(onClick = { scope.launch { dao.clearActive(); dao.setActive(school.id) } }) { Text(if (school.id == active?.id) "Aktiv" else "Wählen") }; TextButton(onClick = { scope.launch { dao.delete(school); secret.edit().remove(school.id.toString()).apply() } }) { Text("Löschen") } } } }
                                Button(onClick = { add = true }) { Text("Schule hinzufügen") }
                            }
                            2 -> { Text("Update & Download", style = MaterialTheme.typography.headlineMedium); Text("Installiert: ${BuildConfig.VERSION_NAME}"); Text("Beta und stabile Versionen findest du auf der Downloadseite. Lade APKs nur aus vertrauenswürdigen Quellen herunter."); Button(onClick = { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/st65ph/mein-stundenplan/releases"))) }) { Text("Downloads öffnen") } }
                        }
                    }
                }
                if (add) AlertDialog(onDismissRequest = { add = false }, title = { Text("Schule hinzufügen") }, text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(schoolName, { schoolName = it }, label = { Text("Schulname (optional)") }, singleLine = true)
                    OutlinedTextField(number, { number = it }, label = { Text("Schulnummer") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                    var usernameMenuExpanded by remember { mutableStateOf(false) }
                    Box {
                        OutlinedButton(onClick = { usernameMenuExpanded = true }, modifier = Modifier.fillMaxWidth()) {
                            Text("Benutzername: $username ▾")
                        }
                        DropdownMenu(expanded = usernameMenuExpanded, onDismissRequest = { usernameMenuExpanded = false }) {
                            listOf("schueler", "lehrer").forEach { option ->
                                DropdownMenuItem(text = { Text(option) }, onClick = { username = option; usernameMenuExpanded = false })
                            }
                        }
                    }
                    OutlinedTextField(password, { password = it }, label = { Text("Passwort") }, visualTransformation = PasswordVisualTransformation(), singleLine = true)
                } }, confirmButton = { TextButton(enabled = number.matches(Regex("[0-9]{1,12}")) && username.isNotBlank() && password.isNotBlank(), onClick = { scope.launch { val id = dao.insert(School(name = schoolName, schoolNumber = number, username = username, isActive = schools.isEmpty())); secret.edit().putString(id.toString(), password).apply(); password = ""; number = ""; schoolName = ""; add = false } }) { Text("Speichern") } }, dismissButton = { TextButton(onClick = { add = false; password = "" }) { Text("Abbrechen") } })
            }
        }
    }
}
