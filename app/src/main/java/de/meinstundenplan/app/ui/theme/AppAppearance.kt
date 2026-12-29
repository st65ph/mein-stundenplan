package de.meinstundenplan.app.ui.theme

import android.content.Context
import android.view.Window
import androidx.core.view.WindowCompat
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp

enum class AppDesign(val label: String) {
    SIMPLE("Schlicht"), FOREST("Wald"), OCEAN("Meer"), SUNSET("Sonnenuntergang"), CUSTOM("Eigene Farben")
}
enum class DisplayMode(val label: String) { SYSTEM("System"), LIGHT("Hell"), DARK("Dunkel") }

data class Appearance(
    val design: AppDesign = AppDesign.SIMPLE,
    val mode: DisplayMode = DisplayMode.SYSTEM,
    val primary: String = "#6750A4",
    val background: String = "#FFF8F0",
    val font: String = "SYSTEM"
)

internal fun validHex(value: String) = value.matches(Regex("#[0-9a-fA-F]{6}"))

class AppearanceStore(private val context: Context) {
    private val prefs = context.getSharedPreferences("appearance", Context.MODE_PRIVATE)
    fun load(): Appearance {
        val design = AppDesign.entries.find { it.name == prefs.getString("design", null) } ?: AppDesign.SIMPLE
        val mode = DisplayMode.entries.find { it.name == prefs.getString("mode", null) } ?: DisplayMode.SYSTEM
        val primary = prefs.getString("primary", null)?.takeIf(::validHex) ?: "#6750A4"
        val background = prefs.getString("background", null)?.takeIf(::validHex) ?: "#FFF8F0"
        val savedFont = prefs.getString("font", null) ?: "SYSTEM"
        val font = when {
            savedFont in setOf("SYSTEM", "SERIF", "MONOSPACE", "CURSIVE") -> savedFont
            savedFont.startsWith("custom:") && ImportedFontStore(context).file(savedFont.removePrefix("custom:")) != null -> savedFont
            else -> "SYSTEM"
        }
        return Appearance(design, mode, primary, background, font)
    }
    fun save(value: Appearance) {
        prefs.edit().putString("design", value.design.name).putString("mode", value.mode.name)
            .putString("primary", value.primary).putString("background", value.background).putString("font", value.font).apply()
    }
}

internal fun useDarkStatusIcons(color: Color): Boolean = color.luminance() > 0.179f
private fun contentFor(color: Color): Color = if (useDarkStatusIcons(color)) Color.Black else Color.White

@Composable
fun AppAppearanceTheme(appearance: Appearance, window: Window, content: @Composable () -> Unit) {
    val dark = when (appearance.mode) {
        DisplayMode.SYSTEM -> isSystemInDarkTheme()
        DisplayMode.LIGHT -> false
        DisplayMode.DARK -> true
    }
    val context = androidx.compose.ui.platform.LocalContext.current
    val default = if (dark) darkColorScheme() else lightColorScheme()
    val colors = when (appearance.design) {
        AppDesign.SIMPLE -> if (android.os.Build.VERSION.SDK_INT >= 31) {
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        } else default
        AppDesign.FOREST -> if (dark) darkColorScheme(
            primary = Color(0xFFA5D4A6), onPrimary = Color(0xFF073915),
            primaryContainer = Color(0xFF285132), onPrimaryContainer = Color(0xFFC1F0C0),
            background = Color(0xFF101510), surface = Color(0xFF101510),
            surfaceVariant = Color(0xFF404941), onSurfaceVariant = Color(0xFFC0C9BF)
        ) else lightColorScheme(
            primary = Color(0xFF386A42), onPrimary = Color.White,
            primaryContainer = Color(0xFFB8F1BE), onPrimaryContainer = Color(0xFF00210A),
            background = Color(0xFFF6FBF2), surface = Color(0xFFF6FBF2),
            surfaceVariant = Color(0xFFDDE5D9), onSurfaceVariant = Color(0xFF414941)
        )
        AppDesign.OCEAN -> if (dark) darkColorScheme(
            primary = Color(0xFF9DCAED), onPrimary = Color(0xFF00344C),
            primaryContainer = Color(0xFF174B64), onPrimaryContainer = Color(0xFFC7E7FF),
            background = Color(0xFF101418), surface = Color(0xFF101418),
            surfaceVariant = Color(0xFF3F4850), onSurfaceVariant = Color(0xFFBFC8D1)
        ) else lightColorScheme(
            primary = Color(0xFF286481), onPrimary = Color.White,
            primaryContainer = Color(0xFFC3E8FF), onPrimaryContainer = Color(0xFF001E2F),
            background = Color(0xFFF6FAFD), surface = Color(0xFFF6FAFD),
            surfaceVariant = Color(0xFFDCE4EB), onSurfaceVariant = Color(0xFF3F4850)
        )
        AppDesign.SUNSET -> if (dark) darkColorScheme(
            primary = Color(0xFFFFB4A1), onPrimary = Color(0xFF5C1905),
            primaryContainer = Color(0xFF7E2F19), onPrimaryContainer = Color(0xFFFFDBD0),
            background = Color(0xFF1A110F), surface = Color(0xFF1A110F),
            surfaceVariant = Color(0xFF53433E), onSurfaceVariant = Color(0xFFD8C2BC)
        ) else lightColorScheme(
            primary = Color(0xFF9D4229), onPrimary = Color.White,
            primaryContainer = Color(0xFFFFDBD0), onPrimaryContainer = Color(0xFF390B00),
            background = Color(0xFFFFF8F5), surface = Color(0xFFFFF8F5),
            surfaceVariant = Color(0xFFF5DDD6), onSurfaceVariant = Color(0xFF53433E)
        )
        AppDesign.CUSTOM -> {
            val primary = Color(android.graphics.Color.parseColor(appearance.primary))
            val background = Color(android.graphics.Color.parseColor(appearance.background))
            val variant = lerp(background, primary, 0.08f)
            val container = lerp(background, primary, 0.16f)
            default.copy(primary = primary, onPrimary = contentFor(primary),
                primaryContainer = container, onPrimaryContainer = contentFor(container),
                background = background, onBackground = contentFor(background),
                surface = background, onSurface = contentFor(background),
                surfaceVariant = variant, onSurfaceVariant = contentFor(variant))
        }
    }
    // The window owns the status-bar area on the supported Android versions. Match it
    // to the surface used by the toolbar and onboarding, not to the system theme.
    val surface = colors.surface
    SideEffect {
        @Suppress("DEPRECATION")
        window.statusBarColor = surface.toArgb()
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = useDarkStatusIcons(surface)
        if (android.os.Build.VERSION.SDK_INT >= 29) {
            window.isStatusBarContrastEnforced = false
        }
    }
    val family = remember(appearance.font) {
        when (appearance.font) {
            "SERIF" -> FontFamily.Serif
            "MONOSPACE" -> FontFamily.Monospace
            "CURSIVE" -> FontFamily.Cursive
            else -> if (appearance.font.startsWith("custom:")) {
                val file = ImportedFontStore(context).file(appearance.font.removePrefix("custom:"))
                file?.let { runCatching { FontFamily(Font(it)) }.getOrNull() } ?: FontFamily.Default
            } else FontFamily.Default
        }
    }
    val typography = remember(family) { typographyWithFamily(family) }
    MaterialTheme(colorScheme = colors, typography = typography, content = content)
}

private fun typographyWithFamily(family: FontFamily): Typography {
    val t = Typography()
    return Typography(
        displayLarge = t.displayLarge.copy(fontFamily = family), displayMedium = t.displayMedium.copy(fontFamily = family), displaySmall = t.displaySmall.copy(fontFamily = family),
        headlineLarge = t.headlineLarge.copy(fontFamily = family), headlineMedium = t.headlineMedium.copy(fontFamily = family), headlineSmall = t.headlineSmall.copy(fontFamily = family),
        titleLarge = t.titleLarge.copy(fontFamily = family), titleMedium = t.titleMedium.copy(fontFamily = family), titleSmall = t.titleSmall.copy(fontFamily = family),
        bodyLarge = t.bodyLarge.copy(fontFamily = family), bodyMedium = t.bodyMedium.copy(fontFamily = family), bodySmall = t.bodySmall.copy(fontFamily = family),
        labelLarge = t.labelLarge.copy(fontFamily = family), labelMedium = t.labelMedium.copy(fontFamily = family), labelSmall = t.labelSmall.copy(fontFamily = family)
    )
}

@Composable
fun AppearanceSettings(appearance: Appearance, onChange: (Appearance) -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val store = remember { ImportedFontStore(context) }
    val scope = rememberCoroutineScope()
    val latestAppearance by rememberUpdatedState(appearance)
    val latestOnChange by rememberUpdatedState(onChange)
    var imported by remember { mutableStateOf(store.list()) }
    var busy by remember { mutableStateOf(false) }
    var fontNotice by remember { mutableStateOf("") }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null && !busy) {
            busy = true
            scope.launch {
                try {
                    val font = withContext(Dispatchers.IO) { store.import(uri) }
                    imported = store.list()
                    latestOnChange(latestAppearance.copy(font = "custom:${font.id}"))
                    fontNotice = "Schriftart importiert und ausgewählt."
                } catch (e: Exception) {
                    if (e is kotlinx.coroutines.CancellationException) throw e
                    fontNotice = e.message ?: "Die Schriftart konnte nicht importiert werden."
                } finally { busy = false }
            }
        }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Gestalte deine App", style = MaterialTheme.typography.headlineSmall)
        Text("Wähle ein Design und den Anzeigemodus. Deine Auswahl wird auf diesem Gerät gespeichert.")
        Text("Design", style = MaterialTheme.typography.titleMedium)
        AppDesign.entries.forEach { design ->
            FilterChip(selected = appearance.design == design, onClick = { onChange(appearance.copy(design = design)) }, label = { Text(design.label) })
        }
        Text("Anzeigemodus", style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DisplayMode.entries.forEach { mode ->
                FilterChip(selected = appearance.mode == mode, onClick = { onChange(appearance.copy(mode = mode)) }, label = { Text(mode.label) })
            }
        }
        Text("Schriftart", style = MaterialTheme.typography.titleMedium)
        Text("Die Schrift gilt für die gesamte App. Eigene TTF- oder OTF-Dateien werden nur auf diesem Gerät gespeichert (maximal 10 MB pro Datei).", style = MaterialTheme.typography.bodySmall)
        listOf("SYSTEM" to "Standard", "SERIF" to "Serifen", "MONOSPACE" to "Schreibmaschine", "CURSIVE" to "Handschrift").forEach { (id, label) ->
            FilterChip(selected = appearance.font == id, onClick = { onChange(appearance.copy(font = id)) }, label = { Text(label) })
        }
        imported.forEach { font ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                FilterChip(selected = appearance.font == "custom:${font.id}", onClick = { onChange(appearance.copy(font = "custom:${font.id}")) }, label = { Text(font.name, maxLines = 1) }, modifier = Modifier.weight(1f))
                TextButton(enabled = !busy, onClick = {
                    try {
                        if (appearance.font == "custom:${font.id}") onChange(appearance.copy(font = "SYSTEM"))
                        store.delete(font.id)
                        imported = store.list()
                        fontNotice = "Schriftart entfernt."
                    } catch (e: Exception) { fontNotice = e.message ?: "Entfernen fehlgeschlagen." }
                }) { Text("Entfernen") }
            }
        }
        OutlinedButton(enabled = !busy && imported.size < 10, onClick = { picker.launch(arrayOf("*/*")) }) { Text(if (busy) "Wird importiert …" else "Schriftart importieren") }
        if (imported.size >= 10) Text("Maximal zehn eigene Schriftarten.", style = MaterialTheme.typography.bodySmall)
        if (fontNotice.isNotBlank()) Text(fontNotice, style = MaterialTheme.typography.bodySmall)
        if (appearance.design == AppDesign.CUSTOM) {
            var primary by remember(appearance.primary) { mutableStateOf(appearance.primary) }
            var background by remember(appearance.background) { mutableStateOf(appearance.background) }
            Text("Eigene Farben", style = MaterialTheme.typography.titleMedium)
            Text("Hex-Farbwerte im Format #RRGGBB. Die eigenen Hintergrundfarben gelten für alle Anzeigemodi.")
            OutlinedTextField(primary, { primary = it }, label = { Text("Akzentfarbe") }, singleLine = true,
                isError = !validHex(primary), keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters))
            OutlinedTextField(background, { background = it }, label = { Text("Hintergrundfarbe") }, singleLine = true,
                isError = !validHex(background), keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters))
            Button(enabled = validHex(primary) && validHex(background), onClick = {
                onChange(appearance.copy(primary = primary.uppercase(), background = background.uppercase()))
            }) { Text("Farben übernehmen") }
        }
        Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp)) {
            Text("Vorschau", style = MaterialTheme.typography.titleMedium)
            Text("So sehen Karten und Schaltflächen aus.")
            Button(onClick = {}) { Text("Beispiel") }
        } }
    }
}
