package de.meinstundenplan.app.ui.plan

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Today
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.ViewWeek
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.meinstundenplan.app.data.model.Favorite
import de.meinstundenplan.app.data.model.PlanType
import de.meinstundenplan.app.ui.favorites.planTypeLabel
import java.time.LocalDate

private val germanMonths = listOf("Jan.", "Feb.", "März", "Apr.", "Mai", "Juni", "Juli", "Aug.", "Sept.", "Okt.", "Nov.", "Dez.")
private fun formattedDay(date: LocalDate, withYear: Boolean): String =
    "${date.dayOfMonth}. ${germanMonths[date.monthValue - 1]}" + if (withYear) " ${date.year}" else ""

internal fun planDateLabel(date: LocalDate, week: Boolean): String {
    if (!week) return formattedDay(date, true)
    val days = schoolWeek(date)
    return "${formattedDay(days.first(), days.first().year != days.last().year)} – ${formattedDay(days.last(), true)}"
}

@Composable
fun PlanDateHeader(date: LocalDate, week: Boolean, onToday: () -> Unit, onPrevious: () -> Unit, onNext: () -> Unit, onSettings: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surface) {
        Row(Modifier.fillMaxWidth().statusBarsPadding(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onToday) { Icon(Icons.Default.Today, contentDescription = "Heute") }
            IconButton(onClick = onPrevious) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = if (week) "Vorherige Woche" else "Vorheriger Tag") }
            Text(planDateLabel(date, week), modifier = Modifier.weight(1f), textAlign = TextAlign.Center,
                style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 2)
            IconButton(onClick = onNext) { Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = if (week) "Nächste Woche" else "Nächster Tag") }
            IconButton(onClick = onSettings) { Icon(Icons.Default.Settings, contentDescription = "Einstellungen") }
        }
    }
}

@Composable
fun PlanActionBar(
    type: PlanType, selection: String, names: List<String>, favorites: List<Favorite>, week: Boolean, loading: Boolean,
    onType: (PlanType) -> Unit, onSelection: (String) -> Unit, onFavorite: (Favorite) -> Unit,
    onManageFavorites: () -> Unit, onToggleView: () -> Unit, onRefresh: () -> Unit
) {
    var typeMenu by remember { mutableStateOf(false) }
    var selectionMenu by remember { mutableStateOf(false) }
    var favoriteMenu by remember { mutableStateOf(false) }
    Surface(color = MaterialTheme.colorScheme.primaryContainer, contentColor = MaterialTheme.colorScheme.onPrimaryContainer) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box {
                IconButton(onClick = { typeMenu = true }) { Icon(Icons.Default.FilterList, contentDescription = "Planart wählen: ${planTypeLabel(type)}") }
                DropdownMenu(expanded = typeMenu, onDismissRequest = { typeMenu = false }) {
                    PlanType.entries.forEach { option -> DropdownMenuItem(text = { Text(planTypeLabel(option)) }, onClick = { typeMenu = false; onType(option) }) }
                }
            }
            IconButton(onClick = onToggleView) {
                Icon(if (week) Icons.Default.ViewAgenda else Icons.Default.ViewWeek, contentDescription = if (week) "Zur Tagesansicht wechseln" else "Zur Wochenansicht wechseln")
            }
            Box(Modifier.weight(1f)) {
                TextButton(onClick = { selectionMenu = true }, modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 4.dp)) {
                    Text(selection.ifEmpty { "Auswahl" } + " ▾", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                DropdownMenu(expanded = selectionMenu, onDismissRequest = { selectionMenu = false }) {
                    if (names.isEmpty()) DropdownMenuItem(text = { Text("Kein Plan geladen") }, onClick = {}, enabled = false)
                    names.forEach { name -> DropdownMenuItem(text = { Text(name) }, onClick = { selectionMenu = false; onSelection(name) }) }
                }
            }
            Box {
                IconButton(onClick = { favoriteMenu = true }) { Icon(Icons.Default.Star, contentDescription = "Favoriten") }
                DropdownMenu(expanded = favoriteMenu, onDismissRequest = { favoriteMenu = false }) {
                    favorites.forEach { favorite ->
                        val favoriteType = PlanType.entries.find { it.name == favorite.planType }
                        if (favoriteType != null) DropdownMenuItem(text = { Text("${favorite.name} · ${planTypeLabel(favoriteType)}") }, onClick = { favoriteMenu = false; onFavorite(favorite) })
                    }
                    if (favorites.isNotEmpty()) HorizontalDivider()
                    DropdownMenuItem(text = { Text("Favoriten verwalten") }, onClick = { favoriteMenu = false; onManageFavorites() })
                }
            }
            IconButton(onClick = onRefresh, enabled = !loading) { Icon(Icons.Default.Refresh, contentDescription = "Plan aktualisieren") }
        }
    }
}
