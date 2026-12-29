package de.meinstundenplan.app.ui.plan

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.meinstundenplan.app.data.holidays.germanStates

@Composable
fun SchoolOptions(state: String, derived: Boolean, onState: (String) -> Unit, onDerived: (Boolean) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Box {
            OutlinedButton(onClick = { expanded = true }) { Text("Ferien: ${germanStates[state] ?: "Aus"} ▾") }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }, modifier = Modifier.heightIn(max = 360.dp)) {
                DropdownMenuItem(text = { Text("Aus") }, onClick = { expanded = false; onState("") })
                germanStates.forEach { (code, name) -> DropdownMenuItem(text = { Text(name) }, onClick = { expanded = false; onState(code) }) }
            }
        }
        if (state.isNotEmpty()) Text("Ferientermine von schulferien-api.de; Bundesland und Jahr werden übertragen. Angaben ohne Gewähr, bewegliche Ferientage können fehlen.", style = MaterialTheme.typography.bodySmall)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column(Modifier.weight(1f)) {
                Text("Lehrer und Räume aus Klassenplänen")
                Text("Nur verfügbare Einträge; kein vollständiger Belegungsplan.", style = MaterialTheme.typography.bodySmall)
            }
            Switch(checked = derived, onCheckedChange = onDerived)
        }
    }
}
