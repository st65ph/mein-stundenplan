package de.meinstundenplan.app

import android.os.Bundle
import android.content.Intent
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import de.meinstundenplan.app.data.local.AppDatabase
import de.meinstundenplan.app.data.model.*
import de.meinstundenplan.app.ui.theme.AppAppearanceTheme
import de.meinstundenplan.app.ui.theme.AppearanceSettings
import de.meinstundenplan.app.ui.theme.AppearanceStore
import de.meinstundenplan.app.ui.plan.WeekDayResult
import de.meinstundenplan.app.ui.plan.WeekGrid
import de.meinstundenplan.app.ui.plan.CompactDayList
import de.meinstundenplan.app.ui.plan.CompactWeekGrid
import de.meinstundenplan.app.ui.plan.PlanDateHeader
import de.meinstundenplan.app.ui.plan.PlanActionBar
import de.meinstundenplan.app.ui.plan.schoolWeek
import de.meinstundenplan.app.ui.plan.SchoolOptions
import de.meinstundenplan.app.data.derived.derivePlan
import de.meinstundenplan.app.data.holidays.HolidayClient
import de.meinstundenplan.app.data.holidays.SchoolHoliday
import de.meinstundenplan.app.ui.favorites.FavoriteSettings
import de.meinstundenplan.app.ui.favorites.planTypeLabel
import kotlinx.coroutines.launch
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.CancellationException
import javax.net.ssl.SSLHandshakeException
import java.time.LocalDate
import java.time.format.DateTimeFormatter

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val database = AppDatabase.getInstance(this)
        val dao = database.schoolDao()
        val favoriteDao = database.favoriteDao()
        val secret = androidx.security.crypto.EncryptedSharedPreferences.create(this, "credentials", androidx.security.crypto.MasterKey.Builder(this).setKeyScheme(androidx.security.crypto.MasterKey.KeyScheme.AES256_GCM).build(), androidx.security.crypto.EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV, androidx.security.crypto.EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM)
        val appearanceStore = AppearanceStore(this)
        val planPreferences = getSharedPreferences("plan_display", MODE_PRIVATE)
        setContent {
            var schoolOptionsVersion by remember { mutableIntStateOf(0) }
            var compact by remember { mutableStateOf(planPreferences.getBoolean("compact", true)) }
            var appearance by remember { mutableStateOf(appearanceStore.load()) }
            AppAppearanceTheme(appearance) {
                val schools by dao.observeAll().collectAsState(initial = emptyList())
                val allFavorites by favoriteDao.observeAll().collectAsState(initial = emptyList())
                var favoriteNotice by remember { mutableStateOf("") }
                var page by remember { mutableStateOf(0) } // 0: Plan, 1: Einstellungen, 2: Updates, 3: Design
                var add by remember { mutableStateOf(false) }
                var serverSuffix by remember { mutableIntStateOf(0) }
                var schoolName by remember { mutableStateOf("") }; var number by remember { mutableStateOf("") }; var username by remember { mutableStateOf("schueler") }; var password by remember { mutableStateOf("") }
                var date by remember { mutableStateOf(LocalDate.now()) }; var type by remember { mutableStateOf(PlanType.KLASSEN) }
                var weekView by remember { mutableStateOf(false) }
                var refreshGeneration by remember { mutableIntStateOf(0) }
                var weekDays by remember { mutableStateOf<List<WeekDayResult>>(emptyList()) }
                var plan by remember { mutableStateOf<TimetableDay?>(null) }; var selection by remember { mutableStateOf("") }; var message by remember { mutableStateOf("") }; var loading by remember { mutableStateOf(false) }
                val active = schools.firstOrNull { it.isActive } ?: schools.firstOrNull()
                val scope = rememberCoroutineScope()
                val holidayState = remember(active?.id, schoolOptionsVersion) { active?.let { planPreferences.getString("holiday_state_${it.id}", "") } ?: "" }
                val derivedEnabled = remember(active?.id, schoolOptionsVersion) { active?.let { planPreferences.getBoolean("derived_${it.id}", false) } ?: false }
                var holidays by remember { mutableStateOf<List<SchoolHoliday>>(emptyList()) }
                var holidayError by remember { mutableStateOf("") }
                LaunchedEffect(active?.id, holidayState, date, weekView, refreshGeneration) {
                    holidays = emptyList(); holidayError = ""
                    if (holidayState.isNotEmpty()) {
                        val dates = if (weekView) schoolWeek(date) else listOf(date)
                        val years = dates.flatMap { listOf(it.year - 1, it.year) }.toSet()
                        try { holidays = HolidayClient.load(holidayState, years) }
                        catch (e: CancellationException) { throw e }
                        catch (e: Exception) { holidayError = "Ferientermine konnten nicht geladen werden." }
                    }
                }
                val favorites = allFavorites.filter { it.schoolId == active?.id }
                LaunchedEffect(active?.id) { selection = ""; favoriteNotice = "" }
                LaunchedEffect(active?.id, active?.serverSuffix, date, type, weekView, refreshGeneration, derivedEnabled) {
                    plan = null; weekDays = emptyList(); message = ""
                    if (active != null) {
                        loading = true
                        val client = PlanClient()
                        val passwordForSchool = secret.getString(active.id.toString(), "") ?: ""
                        suspend fun loadDay(day: LocalDate): TimetableDay {
                            val derived = derivedEnabled && type != PlanType.KLASSEN
                            val loaded = client.load(active, passwordForSchool, if (derived) PlanType.KLASSEN else type, day)
                            return if (derived) derivePlan(loaded, type) else loaded
                        }
                        if (weekView) {
                            weekDays = coroutineScope {
                                schoolWeek(date).map { day ->
                                    async {
                                        try {
                                            WeekDayResult(day, plan = loadDay(day))
                                        } catch (e: CancellationException) {
                                            throw e
                                        } catch (e: Exception) {
                                            WeekDayResult(day, error = planError(e))
                                        }
                                    }
                                }.awaitAll()
                            }
                            val names = weekDays.flatMap { it.plan?.classes?.keys.orEmpty() }.distinct().sorted()
                            if (selection.isEmpty() && names.isNotEmpty()) selection = names.first()
                        } else {
                            try {
                                val loaded = loadDay(date)
                                plan = loaded
                                if (selection.isEmpty() && loaded.classes.isNotEmpty()) selection = loaded.classes.keys.sorted().first()
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                message = planError(e)
                            }
                        }
                    }
                    loading = false
                }
                BackHandler(enabled = page != 0) { page = if (page > 1) 1 else 0 }
                Scaffold(
                    topBar = {
                        if (page == 0 && compact && active != null) {
                            PlanDateHeader(date, weekView,
                                onToday = { date = LocalDate.now() },
                                onPrevious = { date = if (weekView) date.minusWeeks(1) else date.minusDays(1) },
                                onNext = { date = if (weekView) date.plusWeeks(1) else date.plusDays(1) },
                                onSettings = { page = 1 })
                        } else Row(Modifier.fillMaxWidth().statusBarsPadding().padding(start = 20.dp, end = 8.dp, top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(when (page) { 1 -> "Einstellungen"; 2 -> "Update & Download"; 3 -> "App-Design"; 4 -> "Favoriten"; else -> "Mein Stundenplan" }, modifier = Modifier.weight(1f).padding(top = 12.dp), style = MaterialTheme.typography.titleLarge)
                            if (page != 0) IconButton(onClick = { page = if (page > 1) 1 else 0 }) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück")
                            } else IconButton(onClick = { page = 1 }) {
                                Icon(Icons.Default.Settings, contentDescription = "Einstellungen")
                            }
                        }
                    },
                    bottomBar = {
                        if (schools.isNotEmpty()) {
                            val selectedIndex = schools.indexOfFirst { it.id == active?.id }.coerceAtLeast(0)
                            ScrollableTabRow(selectedTabIndex = selectedIndex, modifier = Modifier.navigationBarsPadding(), edgePadding = 8.dp) {
                                schools.forEach { school ->
                                    Tab(selected = active?.id == school.id, onClick = {
                                        page = 0
                                        if (active?.id != school.id) scope.launch { dao.activate(school.id) }
                                    }, text = { Text(school.displayName, maxLines = 1) }, icon = { Icon(Icons.Default.School, contentDescription = null) })
                                }
                            }
                        }
                    }
                ) { padding ->
                    Column(Modifier.padding(padding).fillMaxSize().padding(if (page == 0 && compact && active != null) 0.dp else 20.dp), verticalArrangement = Arrangement.spacedBy(if (page == 0 && compact) 4.dp else 12.dp)) {
                        when(page) {
                            0 -> {
                                if (!compact || active == null) {
                                    Text("Dein Stundenplan", style = MaterialTheme.typography.headlineMedium)
                                    Text(active?.displayName ?: "Füge zuerst eine Schule hinzu.", style = MaterialTheme.typography.bodyLarge)
                                }
                                if (active == null) Button(onClick = { add = true }) { Text("Schule hinzufügen") }
                                val names = if (weekView) weekDays.flatMap { it.plan?.classes?.keys.orEmpty() }.distinct().sorted() else plan?.classes?.keys?.sorted().orEmpty()
                                if (compact && active != null) {
                                    PlanActionBar(type, selection, names, favorites, weekView, loading,
                                        onType = { selectedType -> if (type != selectedType) { type = selectedType; selection = "" } },
                                        onSelection = { selection = it },
                                        onFavorite = { favorite ->
                                            PlanType.entries.find { it.name == favorite.planType }?.let { type = it; selection = favorite.name }
                                        },
                                        onManageFavorites = { favoriteNotice = ""; page = 4 },
                                        onToggleView = { weekView = !weekView },
                                        onRefresh = { refreshGeneration++ })
                                } else {
                                    if (favorites.isNotEmpty()) {
                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            items(favorites, key = { "${it.schoolId}:${it.planType}:${it.name}" }) { favorite ->
                                                val favoriteType = PlanType.entries.find { it.name == favorite.planType }
                                                if (favoriteType != null) FilterChip(
                                                    selected = type == favoriteType && selection == favorite.name,
                                                    onClick = { type = favoriteType; selection = favorite.name },
                                                    label = { Text("★ ${favorite.name} · ${planTypeLabel(favoriteType)}", maxLines = 1) }
                                                )
                                            }
                                        }
                                    }
                                    if (compact) {
                                        var typeExpanded by remember { mutableStateOf(false) }
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Box {
                                                OutlinedButton(onClick = { typeExpanded = true }, contentPadding = PaddingValues(horizontal = 10.dp)) {
                                                    Text(when(type) { PlanType.KLASSEN -> "Klassen ▾"; PlanType.LEHRER -> "Lehrer ▾"; PlanType.RAEUME -> "Räume ▾" })
                                                }
                                                DropdownMenu(expanded = typeExpanded, onDismissRequest = { typeExpanded = false }) {
                                                    PlanType.entries.forEach { t -> DropdownMenuItem(text = { Text(when(t) { PlanType.KLASSEN -> "Klassen"; PlanType.LEHRER -> "Lehrer"; PlanType.RAEUME -> "Räume" }) }, onClick = { if (type != t) { type = t; selection = "" }; typeExpanded = false }) }
                                                }
                                            }
                                            FilterChip(selected = !weekView, onClick = { weekView = false }, label = { Text("Tag") })
                                            FilterChip(selected = weekView, onClick = { weekView = true }, label = { Text("Woche") })
                                        }
                                    } else {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { PlanType.entries.forEach { t -> FilterChip(selected = type == t, onClick = { if (type != t) { type = t; selection = "" } }, label = { Text(when(t) { PlanType.KLASSEN -> "Klassen"; PlanType.LEHRER -> "Lehrer"; PlanType.RAEUME -> "Räume" }) }) } }
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            FilterChip(selected = !weekView, onClick = { weekView = false }, label = { Text("Tag") })
                                            FilterChip(selected = weekView, onClick = { weekView = true }, label = { Text("Woche") })
                                        }
                                    }
                                    val dates = schoolWeek(date)
                                    val label = if (weekView) "${dates.first().format(DateTimeFormatter.ofPattern("dd.MM."))} – ${dates.last().format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))}" else date.format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        OutlinedButton(onClick = { date = if (weekView) date.minusWeeks(1) else date.minusDays(1) }, contentPadding = PaddingValues(horizontal = 16.dp)) { Text("‹") }
                                        Text(label, modifier = Modifier.weight(1f).padding(top = 12.dp), textAlign = TextAlign.Center)
                                        OutlinedButton(onClick = { date = if (weekView) date.plusWeeks(1) else date.plusDays(1) }, contentPadding = PaddingValues(horizontal = 16.dp)) { Text("›") }
                                    }
                                    if (names.isNotEmpty()) {
                                        var expanded by remember { mutableStateOf(false) }
                                        Box {
                                            OutlinedButton(onClick = { expanded = true }) { Text(selection.ifEmpty { "Auswahl" }) }
                                            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                                                names.forEach { key -> DropdownMenuItem(text = { Text(key) }, onClick = { selection = key; expanded = false }) }
                                            }
                                        }
                                    }
                                }
                                if (derivedEnabled && type != PlanType.KLASSEN) Text("Aus Klassenplänen abgeleitet · möglicherweise unvollständig", style = MaterialTheme.typography.labelSmall)
                                if (holidayError.isNotBlank()) Text(holidayError, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                                if (!weekView) holidays.filter { it.contains(date) }.forEach { Text("Ferien: ${it.name}", style = MaterialTheme.typography.labelLarge) }
                                if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
                                if (message.isNotBlank()) Text(message, color = MaterialTheme.colorScheme.error)
                                if (weekView && weekDays.isNotEmpty()) {
                                    if (!compact) Text("Zum Anzeigen aller Tage seitlich wischen", style = MaterialTheme.typography.labelSmall)
                                    if (compact) CompactWeekGrid(weekDays, selection, Modifier.weight(1f), holidays)
                                    else WeekGrid(weekDays, selection, Modifier.weight(1f), holidays)
                                } else if (!weekView && plan != null) {
                                    if (selection.isNotEmpty() && selection !in plan!!.classes) Text("Für $selection gibt es in diesem Plan keinen Eintrag.")
                                    if (compact) CompactDayList(plan!!.classes[selection]?.lessons ?: emptyList(), Modifier.weight(1f))
                                    else LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        items(plan!!.classes[selection]?.lessons ?: emptyList()) { lesson ->
                                            Card(colors = CardDefaults.cardColors(containerColor = if (lesson.isChanged || lesson.isCancelled) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceVariant)) {
                                                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                                                    Text("${lesson.period}. Stunde   ${lesson.subject.orEmpty()}", style = MaterialTheme.typography.titleMedium)
                                                    Text(listOfNotNull(lesson.timeRange.takeIf { it.isNotEmpty() }, lesson.teacher, lesson.room).joinToString(" · "))
                                                    lesson.info?.takeIf { it.isNotBlank() }?.let { Text(it) }
                                                }
                                            }
                                        }
                                    }
                                }

                            }
                            1 -> {
                                Text("Meine Schulen", style = MaterialTheme.typography.headlineSmall)
                                Text("Deine Schulen erscheinen unten in der Navigation.")
                                LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(schools, key = { it.id }) { school ->
                                        Card {
                                            Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                                Column(Modifier.weight(1f)) {
                                                    Text(school.displayName, maxLines = 2)
                                                    Text(school.schoolNumber)
                                                    ServerSelector(school.serverSuffix) { selected ->
                                                        scope.launch { dao.setServer(school.id, selected) }
                                                    }
                                                    SchoolOptions(
                                                        state = remember(school.id, schoolOptionsVersion) { planPreferences.getString("holiday_state_${school.id}", "") ?: "" },
                                                        derived = remember(school.id, schoolOptionsVersion) { planPreferences.getBoolean("derived_${school.id}", false) },
                                                        onState = { planPreferences.edit().putString("holiday_state_${school.id}", it).apply(); schoolOptionsVersion++ },
                                                        onDerived = { planPreferences.edit().putBoolean("derived_${school.id}", it).apply(); schoolOptionsVersion++ }
                                                    )
                                                }
                                                TextButton(onClick = { scope.launch { dao.delete(school); secret.edit().remove(school.id.toString()).apply(); planPreferences.edit().remove("holiday_state_${school.id}").remove("derived_${school.id}").apply() } }) { Text("Löschen") }
                                            }
                                        }
                                    }
                                    item { Button(onClick = { add = true }) { Text("Schule hinzufügen") } }
                                    item {
                                        HorizontalDivider()
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Column(Modifier.weight(1f)) { Text("Kompakter Stundenplan"); Text("Weniger Platz pro Stunde", style = MaterialTheme.typography.bodySmall) }
                                            Switch(checked = compact, onCheckedChange = { compact = it; planPreferences.edit().putBoolean("compact", it).apply() })
                                        }
                                    }
                                    item { TextButton(onClick = { favoriteNotice = ""; page = 4 }) { Text("Favoriten") } }
                                    item { TextButton(onClick = { page = 3 }) { Text("App-Design") } }
                                    item { TextButton(onClick = { page = 2 }) { Text("Update & Download") } }
                                }
                            }
                            4 -> {
                                if (active == null) Text("Füge zuerst eine Schule hinzu, um Favoriten anzulegen.")
                                else {
                                    val availableNames = if (weekView) weekDays.flatMap { it.plan?.classes?.keys.orEmpty() }.distinct().sorted() else plan?.classes?.keys?.sorted().orEmpty()
                                    FavoriteSettings(active.displayName, favorites, type, selection, availableNames, favoriteNotice,
                                        onAdd = { favoriteType, name ->
                                            val schoolId = active.id
                                            scope.launch {
                                                val added = favoriteDao.addIfSpace(Favorite(schoolId, favoriteType.name, name))
                                                favoriteNotice = if (added) "" else "Schon vorhanden oder maximal fünf Favoriten erreicht."
                                            }
                                        },
                                        onRemove = { favorite ->
                                            scope.launch { favoriteDao.remove(favorite.schoolId, favorite.planType, favorite.name); favoriteNotice = "" }
                                        }
                                    )
                                }
                            }
                            3 -> AppearanceSettings(appearance) { updated ->
                                appearance = updated
                                appearanceStore.save(updated)
                            }
                            2 -> { Text("Installiert: ${BuildConfig.VERSION_NAME}"); Text("Beta und stabile Versionen findest du auf der Downloadseite. Lade APKs nur aus vertrauenswürdigen Quellen herunter."); Button(onClick = { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/st65ph/mein-stundenplan/releases"))) }) { Text("Downloads öffnen") } }

                        }
                    }
                }
                if (add) AlertDialog(onDismissRequest = { add = false }, title = { Text("Schule hinzufügen") }, text = { Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                    ServerSelector(serverSuffix) { serverSuffix = it }
                } }, confirmButton = { TextButton(enabled = number.matches(Regex("[0-9]{1,12}")) && username.isNotBlank() && password.isNotBlank(), onClick = { scope.launch { val id = dao.insert(School(name = schoolName, schoolNumber = number, username = username, serverSuffix = serverSuffix, isActive = schools.isEmpty())); secret.edit().putString(id.toString(), password).apply(); password = ""; number = ""; schoolName = ""; serverSuffix = 0; add = false } }) { Text("Speichern") } }, dismissButton = { TextButton(onClick = { add = false; password = "" }) { Text("Abbrechen") } })
            }
        }
    }
}

@Composable
private fun ServerSelector(selected: Int, onSelect: (Int) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { expanded = true }) {
            Text(if (selected == 0) "Server: Standard ▾" else "Server: Zusatz $selected ▾")
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            (0..10).forEach { number ->
                DropdownMenuItem(
                    text = { Text(if (number == 0) "Standard" else "Zusatz $number") },
                    onClick = { expanded = false; onSelect(number) }
                )
            }
        }
    }
}

private fun planError(error: Exception): String = when (error) {
    is PlanNotFoundException -> "Kein Plan gefunden (404)."
    is SSLHandshakeException -> "Die sichere Verbindung zum Download-Server konnte nicht überprüft werden. Bitte Server und Uhrzeit prüfen."
    else -> error.message ?: "Abruf fehlgeschlagen"
}
