package de.meinstundenplan.app

import android.os.Bundle
import android.Manifest
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import de.meinstundenplan.app.data.local.AppDatabase
import de.meinstundenplan.app.data.cache.PlanCache
import de.meinstundenplan.app.data.selection.PlanSelection
import de.meinstundenplan.app.data.selection.PlanSelectionStore
import de.meinstundenplan.app.data.selection.SharedSelectionStorage
import de.meinstundenplan.app.data.model.*
import de.meinstundenplan.app.ui.theme.AppAppearanceTheme
import de.meinstundenplan.app.ui.theme.AppearanceSettings
import de.meinstundenplan.app.ui.theme.AppearanceStore
import de.meinstundenplan.app.ui.plan.WeekDayResult
import de.meinstundenplan.app.ui.plan.WeekGrid
import de.meinstundenplan.app.ui.plan.CompactWeekGrid
import de.meinstundenplan.app.ui.plan.PlanDateHeader
import de.meinstundenplan.app.ui.plan.weekIndicator
import de.meinstundenplan.app.ui.plan.planDateLabel
import de.meinstundenplan.app.ui.plan.PlanActionBar
import de.meinstundenplan.app.ui.plan.SubjectFilterDialog
import de.meinstundenplan.app.ui.plan.availableSubjects
import de.meinstundenplan.app.ui.plan.filterSubjects
import de.meinstundenplan.app.ui.plan.subjectFilterPreferenceKey
import de.meinstundenplan.app.ui.plan.schoolWeek
import de.meinstundenplan.app.ui.plan.SchoolOptions
import de.meinstundenplan.app.ui.plan.SubjectColorSettings
import de.meinstundenplan.app.ui.plan.subjectColor
import de.meinstundenplan.app.data.derived.derivePlan
import de.meinstundenplan.app.data.holidays.HolidayClient
import de.meinstundenplan.app.data.holidays.SchoolHoliday
import de.meinstundenplan.app.ui.onboarding.FirstSchoolIntro
import de.meinstundenplan.app.ui.backup.BackupControls
import de.meinstundenplan.app.sync.*
import de.meinstundenplan.app.ui.favorites.FavoriteSettings
import de.meinstundenplan.app.ui.favorites.planTypeLabel
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.CancellationException
import javax.net.ssl.SSLHandshakeException
import java.time.LocalDate

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val database = AppDatabase.getInstance(this)
        val dao = database.schoolDao()
        val favoriteDao = database.favoriteDao()
        val planCache = PlanCache.get(this)
        HolidayClient.initialize(this)
        val secret = androidx.security.crypto.EncryptedSharedPreferences.create(this, "credentials", androidx.security.crypto.MasterKey.Builder(this).setKeyScheme(androidx.security.crypto.MasterKey.KeyScheme.AES256_GCM).build(), androidx.security.crypto.EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV, androidx.security.crypto.EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM)
        val appearanceStore = AppearanceStore(this)
        val planPreferences = getSharedPreferences("plan_display", MODE_PRIVATE)
        setContent {
            var schoolOptionsVersion by remember { mutableIntStateOf(0) }
            var compact by remember { mutableStateOf(planPreferences.getBoolean("compact", true)) }
            var appearance by remember { mutableStateOf(appearanceStore.load()) }
            AppAppearanceTheme(appearance, window) {
                val loadedSchools by dao.observeAll().collectAsState(initial = null)
                val schools = loadedSchools ?: emptyList()
                var addingFirst by remember { mutableStateOf(false) }
                var started by rememberSaveable { mutableStateOf(planPreferences.getBoolean("first_setup_completed", false)) }
                LaunchedEffect(loadedSchools, addingFirst) {
                    if (!loadedSchools.isNullOrEmpty() && !addingFirst) {
                        started = true
                        planPreferences.edit().putBoolean("first_setup_completed", true).apply()
                    }
                }
                if (loadedSchools == null) {
                    Box(Modifier.fillMaxSize()) { CircularProgressIndicator() }
                } else if (schools.isEmpty() || addingFirst) {
                    FirstSchoolIntro(animate = !started, onAnimationComplete = { started = true }) { name, number, username, password, server, state, derived ->
                        addingFirst = true
                        var id: Long? = null
                        try {
                            id = dao.insert(School(name = name, schoolNumber = number, username = username, serverSuffix = server, isActive = true))
                            check(secret.edit().putString(id.toString(), password).commit())
                            planPreferences.edit().putString("holiday_state_$id", state).putBoolean("derived_$id", derived).putBoolean("first_setup_completed", true).apply()
                        } catch (e: Exception) {
                            id?.let { dao.deleteById(it); secret.edit().remove(it.toString()).apply() }
                            throw e
                        } finally { addingFirst = false }
                    }
                } else {
                val allFavorites by favoriteDao.observeAll().collectAsState(initial = emptyList())
                var favoriteNotice by remember { mutableStateOf("") }
                var page by remember { mutableStateOf(0) } // 0: Plan, 1: Einstellungen, 2: Updates, 3: Design
                var add by remember { mutableStateOf(false) }
                var serverSuffix by remember { mutableIntStateOf(0) }
                var schoolName by remember { mutableStateOf("") }; var number by remember { mutableStateOf("") }; var username by remember { mutableStateOf("schueler") }; var password by remember { mutableStateOf("") }
                var date by remember { mutableStateOf(LocalDate.now()) }
                var showSubjectFilter by remember { mutableStateOf(false) }
                var showClassInput by remember { mutableStateOf(false) }
                var refreshGeneration by remember { mutableIntStateOf(0) }
                var subjectFilterVersion by remember { mutableIntStateOf(0) }
                var subjectColorVersion by remember { mutableIntStateOf(0) }
                val active = schools.firstOrNull { it.isActive } ?: schools.firstOrNull()
                val selectionStore = remember { PlanSelectionStore(SharedSelectionStorage(planPreferences)) }
                var selectedPlan by remember(active?.id) {
                    mutableStateOf(active?.let { selectionStore.load(it.id) } ?: PlanSelection(PlanType.KLASSEN, ""))
                }
                val type = selectedPlan.type
                val selection = selectedPlan.name
                val currentMonday = schoolWeek(date).first()
                var weekDays by remember(active?.id, active?.serverSuffix, type, currentMonday) { mutableStateOf<List<WeekDayResult>>(emptyList()) }
                var loading by remember(active?.id, active?.serverSuffix, type, currentMonday) { mutableStateOf(false) }
                var weekFallback by remember(active?.id, active?.serverSuffix, type, currentMonday) { mutableStateOf<List<WeekDayResult>>(emptyList()) }
                fun selectPlan(value: PlanSelection) {
                    selectedPlan = value
                    active?.let { selectionStore.save(it.id, value) }
                }
                fun selectType(value: PlanType) {
                    if (type != value) selectPlan(active?.let { selectionStore.loadType(it.id, value) } ?: PlanSelection(value, ""))
                }
                val scope = rememberCoroutineScope()
                var automatic by remember { mutableStateOf(syncEnabled(this@MainActivity)) }
                var interval by remember { mutableIntStateOf(syncInterval(this@MainActivity)) }
                var notificationStatus by remember { mutableStateOf(notificationAvailability(this@MainActivity)) }
                var testNotice by remember { mutableStateOf("") }
                val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
                    notificationStatus = notificationAvailability(this@MainActivity)
                }
                val lifecycleOwner = LocalLifecycleOwner.current
                DisposableEffect(lifecycleOwner) {
                    val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_RESUME) notificationStatus = notificationAvailability(this@MainActivity)
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                }
                var askNotificationSetup by remember { mutableStateOf(!syncPreferences(this@MainActivity).getBoolean("setup_explained", false) && !automatic) }
                fun enableAutomatic() {
                    automatic = true
                    syncPreferences(this@MainActivity).edit().putBoolean("enabled", true).apply()
                    schedulePlanChecks(this@MainActivity)
                    if (Build.VERSION.SDK_INT >= 33 && notificationAvailability(this@MainActivity) != null) permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
                if (askNotificationSetup) AlertDialog(
                    onDismissRequest = { askNotificationSetup = false; syncPreferences(this@MainActivity).edit().putBoolean("setup_explained", true).apply() },
                    title = { Text("Über Planänderungen informieren?") },
                    text = { Text("Die App prüft die nächsten fünf Schultage regelmäßig auf Änderungen. Der erste erfolgreiche Abruf ist der Ausgangsstand. Im Hintergrund kann Android die Prüfung verzögern. Du kannst die Funktion später in den Einstellungen ändern.") },
                    confirmButton = { TextButton(onClick = {
                        askNotificationSetup = false
                        syncPreferences(this@MainActivity).edit().putBoolean("setup_explained", true).apply()
                        enableAutomatic()
                    }) { Text("Aktivieren") } },
                    dismissButton = { TextButton(onClick = {
                        askNotificationSetup = false
                        syncPreferences(this@MainActivity).edit().putBoolean("setup_explained", true).apply()
                    }) { Text("Nicht jetzt") } }
                )
                LaunchedEffect(automatic, interval, lifecycleOwner) {
                    if (automatic) lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                        while (true) {
                            try { checkForChanges(this@MainActivity) } catch (e: CancellationException) { throw e } catch (_: Exception) { }
                            refreshGeneration++
                            delay(interval * 60_000L)
                        }
                    }
                }
                val holidayState = remember(active?.id, schoolOptionsVersion) { active?.let { planPreferences.getString("holiday_state_${it.id}", "") } ?: "" }
                val derivedEnabled = remember(active?.id, schoolOptionsVersion) { active?.let { planPreferences.getBoolean("derived_${it.id}", false) } ?: false }
                var holidays by remember { mutableStateOf<List<SchoolHoliday>>(emptyList()) }
                var holidayError by remember { mutableStateOf("") }
                LaunchedEffect(active?.id, holidayState, date, refreshGeneration) {
                    holidays = emptyList(); holidayError = ""
                    if (holidayState.isNotEmpty()) {
                        val dates = schoolWeek(date)
                        val years = dates.flatMap { listOf(it.year - 1, it.year) }.toSet()
                        try {
                            val result = HolidayClient.load(holidayState, years)
                            holidays = result.holidays
                            val messages = mutableListOf<String>()
                            if (result.cachedYears.isNotEmpty()) messages += "Gespeicherte Ferientermine für ${result.cachedYears.sorted().joinToString(", ")} (möglicherweise veraltet)."
                            if (result.unavailableYears.isNotEmpty()) messages += "Ferientermine für ${result.unavailableYears.sorted().joinToString(", ")} konnten nicht geladen werden."
                            holidayError = messages.joinToString(" ")
                        } catch (e: CancellationException) { throw e }
                        catch (e: Exception) { holidayError = "Ferientermine konnten nicht geladen werden." }
                    }
                }
                var classCatalog by remember(active?.id, active?.serverSuffix) { mutableStateOf<TimetableDay?>(null) }
                var catalogNotice by remember(active?.id, active?.serverSuffix) { mutableStateOf("") }
                LaunchedEffect(active?.id, active?.serverSuffix, refreshGeneration) {
                    if (active != null) {
                        val client = PlanClient(planCache)
                        val cached = client.loadCachedCatalog(active)
                        if (cached != null) { classCatalog = cached.first; catalogNotice = "Gespeicherte Klassenliste – wird aktualisiert." }
                        try {
                            val passwordForSchool = secret.getString(active.id.toString(), "") ?: ""
                            classCatalog = client.loadCatalog(active, passwordForSchool)
                            catalogNotice = ""
                        } catch (e: CancellationException) { throw e }
                        catch (_: Exception) {
                            catalogNotice = if (classCatalog != null) "Gespeicherte Klassenliste; möglicherweise veraltet." else "Klassenliste konnte nicht geladen werden."
                        }
                    }
                }
                LaunchedEffect(active?.id, type, classCatalog) {
                    val names = classCatalog?.classes?.keys?.sorted().orEmpty()
                    if (type == PlanType.KLASSEN && selectedPlan.type == type && selectedPlan.name.isEmpty() && names.isNotEmpty()) selectPlan(PlanSelection(type, names.first()))
                }
                val favorites = allFavorites.filter { it.schoolId == active?.id }
                LaunchedEffect(active?.id) { favoriteNotice = "" }
                LaunchedEffect(active?.id, active?.serverSuffix, date, type, refreshGeneration, derivedEnabled) {
                    weekDays = emptyList()
                    if (active != null) {
                        loading = true
                        val client = PlanClient(planCache)
                        val passwordForSchool = secret.getString(active.id.toString(), "") ?: ""
                        val derived = derivedEnabled && type != PlanType.KLASSEN
                        val sourceType = if (derived) PlanType.KLASSEN else type
                        fun displayed(loaded: TimetableDay) = if (derived) derivePlan(loaded, type) else loaded
                        val days = schoolWeek(date)
                        val cached = coroutineScope {
                            days.map { day -> async {
                                val saved = client.loadCached(active, sourceType, day)
                                if (saved != null) WeekDayResult(day, plan = displayed(saved.first), cachedAt = saved.second)
                                else WeekDayResult(day)
                            } }.awaitAll()
                        }
                        weekDays = cached
                        weekDays = coroutineScope {
                            days.mapIndexed { index, day -> async {
                                try {
                                    WeekDayResult(day, plan = displayed(client.load(active, passwordForSchool, sourceType, day)))
                                } catch (e: CancellationException) { throw e }
                                catch (e: Exception) { cached[index].copy(error = planError(e)) }
                            } }.awaitAll()
                        }
                        val names = weekDays.flatMap { it.plan?.classes?.keys.orEmpty() }.distinct().sorted()
                        if (selectedPlan.type == type && selectedPlan.name.isEmpty() && names.isNotEmpty()) selectPlan(PlanSelection(type, names.first()))
                    }
                    loading = false
                }
                // Direct teacher/room plans may omit the header; try dated class plans without
                // ever using the undated catalogue as the current week.
                LaunchedEffect(active?.id, active?.serverSuffix, currentMonday, type, derivedEnabled, refreshGeneration, loading, weekDays) {
                    weekFallback = emptyList()
                    if (active != null && !loading && type != PlanType.KLASSEN && !derivedEnabled && weekDays.none { !it.plan?.weekCode.isNullOrBlank() }) {
                        val client = PlanClient(planCache)
                        val pass = secret.getString(active.id.toString(), "") ?: ""
                        val dates = schoolWeek(date)
                        val cached = coroutineScope { dates.map { day -> async {
                            val saved = client.loadCached(active, PlanType.KLASSEN, day)
                            if (saved != null) WeekDayResult(day, plan = saved.first, cachedAt = saved.second) else WeekDayResult(day)
                        } }.awaitAll() }
                        weekFallback = cached
                        weekFallback = coroutineScope { dates.mapIndexed { index, day -> async {
                            try { WeekDayResult(day, plan = client.load(active, pass, PlanType.KLASSEN, day)) }
                            catch (e: CancellationException) { throw e }
                            catch (_: Exception) { cached[index] }
                        } }.awaitAll() }
                    }
                }
                val displayedWeek = weekIndicator(weekDays, date) ?: if (weekDays.any { !it.plan?.weekCode.isNullOrBlank() }) null else weekIndicator(weekFallback, date)
                BackHandler(enabled = page != 0) { page = if (page > 1) 1 else 0 }
                Scaffold(
                    topBar = {
                        if (page == 0 && compact && active != null) {
                            PlanDateHeader(date, displayedWeek,
                                onToday = { date = LocalDate.now() },
                                onPrevious = { date = date.minusWeeks(1) },
                                onNext = { date = date.plusWeeks(1) },
                                onSettings = { page = 1 })
                        } else Row(Modifier.fillMaxWidth().statusBarsPadding().padding(start = 20.dp, end = 8.dp, top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(when (page) { 1 -> "Einstellungen"; 2 -> "Update & Download"; 3 -> "App-Design"; 4 -> "Favoriten"; 5 -> "Fachfarben"; else -> "Mein Stundenplan" }, modifier = Modifier.weight(1f).padding(top = 12.dp), style = MaterialTheme.typography.titleLarge)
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
                                val names = (weekDays.flatMap { it.plan?.classes?.keys.orEmpty() } + if (type == PlanType.KLASSEN) classCatalog?.classes?.keys.orEmpty() else emptySet()).distinct().sorted()
                                val filterKey = subjectFilterPreferenceKey(active?.id ?: 0L, type, selection)
                                val hiddenSubjects = remember(filterKey, subjectFilterVersion) { planPreferences.getStringSet(filterKey, emptySet())?.toSet() ?: emptySet() }
                                val visibleDays = remember(weekDays, selection, hiddenSubjects) { filterSubjects(weekDays, selection, hiddenSubjects) }
                                if (showClassInput) {
                                    var className by remember(active?.id) { mutableStateOf(if (type == PlanType.KLASSEN) selection else "") }
                                    AlertDialog(onDismissRequest = { showClassInput = false }, title = { Text("Klasse eingeben") },
                                        text = { Column { Text("Gib die Klassenbezeichnung genau wie im Schulplan ein."); OutlinedTextField(className, { className = it }, label = { Text("Klasse") }, singleLine = true) } },
                                        confirmButton = { TextButton(enabled = className.isNotBlank(), onClick = { selectPlan(PlanSelection(PlanType.KLASSEN, className.trim())); showClassInput = false }) { Text("Übernehmen") } },
                                        dismissButton = { TextButton(onClick = { showClassInput = false }) { Text("Abbrechen") } })
                                }
                                if (showSubjectFilter) SubjectFilterDialog(availableSubjects(weekDays, selection, if (type == PlanType.KLASSEN) classCatalog else null), hiddenSubjects,
                                    onChange = { planPreferences.edit().putStringSet(filterKey, it.toSet()).apply(); subjectFilterVersion++ },
                                    onDismiss = { showSubjectFilter = false })
                                if (compact && active != null) {
                                    PlanActionBar(type, selection, names, favorites, loading,
                                        onType = { selectType(it) },
                                        onSelection = { selectPlan(PlanSelection(type, it)) },
                                        onFavorite = { favorite ->
                                            PlanType.entries.find { it.name == favorite.planType }?.let { selectPlan(PlanSelection(it, favorite.name)) }
                                        },
                                        onManageFavorites = { favoriteNotice = ""; page = 4 },
                                        onSubjects = { showSubjectFilter = true },
                                        onRefresh = { refreshGeneration++ },
                                        onEnterClass = { showClassInput = true })
                                } else {
                                    if (favorites.isNotEmpty()) {
                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            items(favorites, key = { "${it.schoolId}:${it.planType}:${it.name}" }) { favorite ->
                                                val favoriteType = PlanType.entries.find { it.name == favorite.planType }
                                                if (favoriteType != null) FilterChip(
                                                    selected = type == favoriteType && selection == favorite.name,
                                                    onClick = { selectPlan(PlanSelection(favoriteType, favorite.name)) },
                                                    label = { Text("★ ${favorite.name} · ${planTypeLabel(favoriteType)}", maxLines = 1) }
                                                )
                                            }
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { PlanType.entries.forEach { t -> FilterChip(selected = type == t, onClick = { selectType(t) }, label = { Text(when(t) { PlanType.KLASSEN -> "Klassen"; PlanType.LEHRER -> "Lehrer"; PlanType.RAEUME -> "Räume" }) }) } }
                                    TextButton(onClick = { showSubjectFilter = true }) { Text("Fächer auswählen") }
                                    val label = planDateLabel(date, displayedWeek)
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        OutlinedButton(onClick = { date = date.minusWeeks(1) }, contentPadding = PaddingValues(horizontal = 16.dp)) { Text("‹") }
                                        Text(label, modifier = Modifier.weight(1f).padding(top = 12.dp), textAlign = TextAlign.Center)
                                        OutlinedButton(onClick = { date = date.plusWeeks(1) }, contentPadding = PaddingValues(horizontal = 16.dp)) { Text("›") }
                                    }
                                    if (names.isNotEmpty() || type == PlanType.KLASSEN) {
                                        var expanded by remember { mutableStateOf(false) }
                                        Box {
                                            OutlinedButton(onClick = { expanded = true }) { Text(selection.ifEmpty { "Auswahl" }) }
                                            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                                                names.forEach { key -> DropdownMenuItem(text = { Text(key) }, onClick = { selectPlan(PlanSelection(type, key)); expanded = false }) }
                                                if (type == PlanType.KLASSEN) DropdownMenuItem(text = { Text("Klasse manuell eingeben") }, onClick = { expanded = false; showClassInput = true })
                                            }
                                        }
                                    }
                                }
                                if (type == PlanType.KLASSEN && catalogNotice.isNotBlank()) Text(catalogNotice, style = MaterialTheme.typography.labelSmall)
                                if (!derivedEnabled && type != PlanType.KLASSEN) Text("Kein Zugriff? In den Schuleinstellungen lässt sich die Ableitung aus Klassenplänen aktivieren.", style = MaterialTheme.typography.labelSmall)
                                if (holidayError.isNotBlank()) Text(holidayError, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                                if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
                                if (hiddenSubjects.isNotEmpty()) Text("${hiddenSubjects.size} Fächer ausgeblendet", style = MaterialTheme.typography.labelSmall)
                                if (weekDays.isNotEmpty()) {
                                    if (!compact) Text("Zum Anzeigen aller Tage seitlich wischen", style = MaterialTheme.typography.labelSmall)
                                    if (compact) CompactWeekGrid(visibleDays, selection, Modifier.weight(1f), holidays, colorForLesson = { lesson -> subjectColorVersion.let { subjectColor(planPreferences, active?.id ?: 0L, lesson) } }, onPreviousWeek = { date = date.minusWeeks(1) }, onNextWeek = { date = date.plusWeeks(1) })
                                    else WeekGrid(visibleDays, selection, Modifier.weight(1f), holidays, colorForLesson = { lesson -> subjectColorVersion.let { subjectColor(planPreferences, active?.id ?: 0L, lesson) } }, onPreviousWeek = { date = date.minusWeeks(1) }, onNextWeek = { date = date.plusWeeks(1) })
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
                                                TextButton(onClick = { scope.launch { removeSchoolWithSyncLock(this@MainActivity, school.id) {
                                                    dao.delete(school); secret.edit().remove(school.id.toString()).apply(); selectionStore.remove(school.id); planCache.removeSchool(school.id); planPreferences.edit().apply {
                                                        remove("holiday_state_${school.id}"); remove("derived_${school.id}")
                                                        planPreferences.all.keys.filter { it.startsWith("subjects_${school.id}_") || it.startsWith("subject_color_${school.id}_") }.forEach { remove(it) }
                                                    }.apply()
                                                } } }) { Text("Löschen") }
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
                                    item {
                                        HorizontalDivider()
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Column(Modifier.weight(1f)) {
                                                Text("Automatisch aktualisieren und benachrichtigen")
                                                Text("Prüft die nächsten fünf Schultage. Favoriten und Fächerauswahl werden berücksichtigt; ohne Favoriten nur allgemeiner Hinweis. Der erste Abruf ist der Ausgangsstand.", style = MaterialTheme.typography.bodySmall)
                                            }
                                            Switch(checked = automatic, onCheckedChange = { enabled ->
                                                if (enabled) enableAutomatic() else {
                                                    automatic = false
                                                    syncPreferences(this@MainActivity).edit().putBoolean("enabled", false).apply()
                                                    schedulePlanChecks(this@MainActivity)
                                                    getSharedPreferences("plan_fingerprints", MODE_PRIVATE).edit().clear().apply()
                                                    snapshotStore(this@MainActivity).edit().clear().apply()
                                                }
                                            })
                                        }
                                        if (automatic) {
                                            var intervalMenu by remember { mutableStateOf(false) }
                                            Box {
                                                OutlinedButton(onClick = { intervalMenu = true }) { Text("Intervall: $interval Minuten ▾") }
                                                DropdownMenu(expanded = intervalMenu, onDismissRequest = { intervalMenu = false }) {
                                                    listOf(5, 10, 15, 30, 60).forEach { minutes -> DropdownMenuItem(text = { Text("$minutes Minuten") }, onClick = {
                                                        interval = minutes; intervalMenu = false
                                                        syncPreferences(this@MainActivity).edit().putInt("minutes", minutes).apply()
                                                        schedulePlanChecks(this@MainActivity)
                                                    }) }
                                                }
                                            }
                                            Text("Im Vordergrund nach Intervall; im Hintergrund frühestens alle 15 Minuten, eventuell später. Benachrichtigungen benötigen die Android-Berechtigung.", style = MaterialTheme.typography.bodySmall)
                                            Text(notificationStatus ?: "Android-Benachrichtigungen sind aktiviert.", style = MaterialTheme.typography.bodySmall, color = if (notificationStatus == null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error)
                                            if (notificationStatus != null) {
                                                if (Build.VERSION.SDK_INT >= 33) TextButton(onClick = { permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }) { Text("Berechtigung anfragen") }
                                                TextButton(onClick = { startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName)) }) { Text("Android-Benachrichtigungseinstellungen öffnen") }
                                            }
                                            TextButton(onClick = {
                                                notificationStatus = notificationAvailability(this@MainActivity)
                                                testNotice = if (sendTestNotification(this@MainActivity)) "Test gesendet. Prüfe die Benachrichtigungsleiste." else "Test nicht gesendet. Prüfe die Android-Benachrichtigungseinstellungen."
                                            }) { Text("Testbenachrichtigung senden") }
                                            if (testNotice.isNotEmpty()) Text(testNotice, style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                    item { BackupControls(importMode = false) }
                                    item { TextButton(onClick = { page = 5 }) { Text("Fachfarben") } }
                                    item { TextButton(onClick = { favoriteNotice = ""; page = 4 }) { Text("Favoriten") } }
                                    item { TextButton(onClick = { page = 3 }) { Text("App-Design") } }
                                    item { TextButton(onClick = { page = 2 }) { Text("Update & Download") } }
                                }
                            }
                            5 -> if (active != null) SubjectColorSettings(availableSubjects(weekDays, selection, classCatalog), planPreferences, active.id) { subjectColorVersion++ }
                            4 -> {
                                if (active == null) Text("Füge zuerst eine Schule hinzu, um Favoriten anzulegen.")
                                else {
                                    val availableNames = weekDays.flatMap { it.plan?.classes?.keys.orEmpty() }.distinct().sorted()
                                    val classNames = (classCatalog?.classes?.keys.orEmpty() + if (type == PlanType.KLASSEN) availableNames else emptyList()).distinct().sorted()
                                    FavoriteSettings(active.displayName, favorites, type, selection, availableNames, classNames, favoriteNotice,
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
