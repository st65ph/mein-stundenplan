package de.meinstundenplan.app.ui.backup

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import de.meinstundenplan.app.data.backup.SetupBackup
import de.meinstundenplan.app.sync.schedulePlanChecks
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private fun Context.activity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.activity()
    else -> null
}

@Composable
fun BackupControls(importMode: Boolean) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val activity = context.activity() as? androidx.activity.ComponentActivity
    val backup = remember { SetupBackup(context) }
    var dialog by remember { mutableStateOf(false) }
    var password by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    fun start(uri: android.net.Uri?) {
        if (uri == null || activity == null) { password = ""; confirmation = ""; return }
        val pass = password.toCharArray(); password = ""; confirmation = ""; busy = true
        activity.lifecycleScope.launch {
            try {
                if (importMode) {
                    backup.restore(uri, pass)
                    schedulePlanChecks(context)
                    activity.recreate()
                } else {
                    backup.export(uri, pass)
                    message = "Verschlüsseltes Backup gespeichert."
                }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { message = if (importMode) "Import fehlgeschlagen. Passwort, Datei und freien Speicher prüfen. Ein Import ist nur ohne eingerichtete Schule möglich." else "Export fehlgeschlagen. Bitte Datei und freien Speicher prüfen." }
            finally { pass.fill('\u0000'); busy = false }
        }
    }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { start(it) }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { start(it) }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        OutlinedButton(enabled = !busy && activity != null, onClick = { message = ""; dialog = true }) { Text(if (busy) "Wird verarbeitet …" else if (importMode) "Setup importieren" else "Setup exportieren") }
        if (message.isNotBlank()) Text(message, style = MaterialTheme.typography.bodySmall)
    }
    if (dialog) AlertDialog(
        onDismissRequest = { dialog = false; password = ""; confirmation = "" },
        title = { Text(if (importMode) "Backup importieren" else "Backup verschlüsseln") },
        text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(if (importMode) "Gib das Backup-Passwort ein. Der Import ist nur möglich, solange keine Schule eingerichtet ist." else "Das Backup enthält Schulpasswörter und Einstellungen. Wähle ein sicheres Passwort und bewahre es getrennt auf. Ohne Passwort ist keine Wiederherstellung möglich.")
            OutlinedTextField(password, { password = it.take(256) }, label = { Text("Backup-Passwort") }, visualTransformation = PasswordVisualTransformation(), singleLine = true)
            if (!importMode) OutlinedTextField(confirmation, { confirmation = it.take(256) }, label = { Text("Passwort wiederholen") }, visualTransformation = PasswordVisualTransformation(), singleLine = true)
        } },
        confirmButton = { TextButton(enabled = if (importMode) password.isNotEmpty() else password.length >= 12 && password == confirmation, onClick = {
            dialog = false
            if (importMode) open.launch(arrayOf("*/*")) else save.launch("mein-stundenplan-backup.mspb")
        }) { Text("Datei auswählen") } },
        dismissButton = { TextButton(onClick = { dialog = false; password = ""; confirmation = "" }) { Text("Abbrechen") } }
    )
}
