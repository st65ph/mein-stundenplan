package de.meinstundenplan.app.ui.favorites

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.meinstundenplan.app.data.model.Favorite
import de.meinstundenplan.app.data.model.PlanType

fun planTypeLabel(type: PlanType) = when (type) {
    PlanType.KLASSEN -> "Klasse"
    PlanType.LEHRER -> "Lehrer"
    PlanType.RAEUME -> "Raum"
}

@Composable
fun FavoriteSettings(
    schoolName: String,
    favorites: List<Favorite>,
    currentType: PlanType,
    currentSelection: String,
    availableNames: List<String>,
    classNames: List<String>,
    notice: String,
    onAdd: (PlanType, String) -> Unit,
    onRemove: (Favorite) -> Unit
) {
    var adding by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(schoolName, style = MaterialTheme.typography.titleLarge)
        Text("${favorites.size} von 5 Favoriten · Für jede Schule separat")
        if (notice.isNotBlank()) Text(notice, color = MaterialTheme.colorScheme.error)
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (favorites.isEmpty()) item { Text("Noch keine Favoriten für diese Schule.") }
            items(favorites, key = { "${it.schoolId}:${it.planType}:${it.name}" }) { favorite ->
                val type = PlanType.entries.find { it.name == favorite.planType }
                Card {
                    Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(Modifier.weight(1f)) { Text(favorite.name, style = MaterialTheme.typography.titleMedium); Text(type?.let(::planTypeLabel) ?: favorite.planType) }
                        TextButton(onClick = { onRemove(favorite) }) { Text("Entfernen") }
                    }
                }
            }
            item {
                Button(enabled = favorites.size < 5, onClick = { adding = true }) { Text("Favorit hinzufügen") }
                if (favorites.size >= 5) Text("Maximal fünf Favoriten. Entferne einen, um einen anderen hinzuzufügen.", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
    if (adding) {
        var type by remember { mutableStateOf(currentType) }
        var name by remember { mutableStateOf(currentSelection) }
        var typeMenu by remember { mutableStateOf(false) }
        var nameMenu by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { adding = false },
            title = { Text("Favorit hinzufügen") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box {
                        OutlinedButton(onClick = { typeMenu = true }) { Text("Art: ${planTypeLabel(type)} ▾") }
                        DropdownMenu(expanded = typeMenu, onDismissRequest = { typeMenu = false }) {
                            PlanType.entries.forEach { option ->
                                DropdownMenuItem(text = { Text(planTypeLabel(option)) }, onClick = { type = option; name = ""; typeMenu = false })
                            }
                        }
                    }
                    val candidates = if (type == PlanType.KLASSEN) classNames else if (type == currentType) availableNames else emptyList()
                    if (candidates.isNotEmpty()) {
                        Box {
                            OutlinedButton(onClick = { nameMenu = true }) { Text("Aus Liste auswählen ▾") }
                            DropdownMenu(expanded = nameMenu, onDismissRequest = { nameMenu = false }) {
                                candidates.forEach { candidate -> DropdownMenuItem(text = { Text(candidate) }, onClick = { name = candidate; nameMenu = false }) }
                            }
                        }
                    }
                    OutlinedTextField(name, { if (it.length <= 60) name = it }, label = { Text("Kürzel") }, singleLine = true)
                    Text("Das Kürzel muss der Bezeichnung im Plan entsprechen. Falls kein Plan geladen ist, kannst du es eingeben.", style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = { TextButton(enabled = name.isNotBlank(), onClick = { onAdd(type, name.trim()); adding = false }) { Text("Hinzufügen") } },
            dismissButton = { TextButton(onClick = { adding = false }) { Text("Abbrechen") } }
        )
    }
}
