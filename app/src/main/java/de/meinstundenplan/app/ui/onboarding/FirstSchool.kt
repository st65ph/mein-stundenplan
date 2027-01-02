package de.meinstundenplan.app.ui.onboarding

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import de.meinstundenplan.app.R
import de.meinstundenplan.app.ui.backup.BackupControls
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import de.meinstundenplan.app.data.holidays.germanStates
import kotlinx.coroutines.launch

@Composable
fun FirstSchool(onSave: suspend (String, String, String, String, Int, String, Boolean) -> Unit) {
    val scope = rememberCoroutineScope()
    var error by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }; var number by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("schueler") }; var password by remember { mutableStateOf("") }
    var server by remember { mutableIntStateOf(0) }; var state by remember { mutableStateOf("") }
    var derived by remember { mutableStateOf(false) }; var saving by remember { mutableStateOf(false) }
    var userMenu by remember { mutableStateOf(false) }; var serverMenu by remember { mutableStateOf(false) }; var stateMenu by remember { mutableStateOf(false) }
    Scaffold { padding ->
        Column(Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Image(painterResource(R.drawable.ic_logo), contentDescription = "Mein Stundenplan", modifier = Modifier.size(48.dp).clip(RoundedCornerShape(20)))
                Text("Herzlich willkommen", style = MaterialTheme.typography.headlineMedium)
            }
            BackupControls(importMode = true)
            Text("Richte zuerst deine Schule ein. Weitere Schulen kannst du später in den Einstellungen hinzufügen. Alle Einstellungen lassen sich später ändern.")
            OutlinedTextField(name, { name = it }, label = { Text("Schulname (optional)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(number, { number = it }, label = { Text("Schulnummer") }, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
            Box {
                OutlinedButton(onClick = { userMenu = true }) { Text("Benutzername: $username ▾") }
                DropdownMenu(expanded = userMenu, onDismissRequest = { userMenu = false }) {
                    listOf("schueler", "lehrer").forEach { option -> DropdownMenuItem(text = { Text(option) }, onClick = { username = option; userMenu = false }) }
                }
            }
            OutlinedTextField(password, { password = it }, label = { Text("Passwort") }, modifier = Modifier.fillMaxWidth(), singleLine = true, visualTransformation = PasswordVisualTransformation())
            Box {
                OutlinedButton(onClick = { serverMenu = true }) { Text(if (server == 0) "Server: Standard ▾" else "Server: Zusatz $server ▾") }
                DropdownMenu(expanded = serverMenu, onDismissRequest = { serverMenu = false }, modifier = Modifier.heightIn(max = 320.dp)) {
                    (0..10).forEach { value -> DropdownMenuItem(text = { Text(if (value == 0) "Standard" else "Zusatz $value") }, onClick = { server = value; serverMenu = false }) }
                }
            }
            Box {
                OutlinedButton(onClick = { stateMenu = true }) { Text("Ferien: ${germanStates[state] ?: "Aus"} ▾") }
                DropdownMenu(expanded = stateMenu, onDismissRequest = { stateMenu = false }, modifier = Modifier.heightIn(max = 320.dp)) {
                    DropdownMenuItem(text = { Text("Aus") }, onClick = { state = ""; stateMenu = false })
                    germanStates.forEach { (code, title) -> DropdownMenuItem(text = { Text(title) }, onClick = { state = code; stateMenu = false }) }
                }
            }
            Text("Ferien: schulferien-api.de erhält Bundesland und Jahr, nicht deine Zugangsdaten.", style = MaterialTheme.typography.bodySmall)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column(Modifier.weight(1f)) { Text("Lehrer und Räume aus Klassenplänen") }
                Switch(checked = derived, onCheckedChange = { derived = it })
            }
            if (error) Text("Die Schule konnte nicht gespeichert werden. Bitte erneut versuchen.", color = MaterialTheme.colorScheme.error)
            Button(enabled = !saving && number.matches(Regex("[0-9]{1,12}")) && password.isNotBlank(), onClick = {
                saving = true; error = false
                scope.launch { try { onSave(name, number, username, password, server, state, derived) } catch (_: Exception) { error = true } finally { saving = false } }
            }) { Text("Schule einrichten") }
        }
    }
}
