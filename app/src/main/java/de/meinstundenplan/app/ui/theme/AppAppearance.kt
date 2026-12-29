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
    val background: String = "#FFF8F0"
)

internal fun validHex(value: String) = value.matches(Regex("#[0-9a-fA-F]{6}"))

class AppearanceStore(context: Context) {
    private val prefs = context.getSharedPreferences("appearance", Context.MODE_PRIVATE)
    fun load(): Appearance {
        val design = AppDesign.entries.find { it.name == prefs.getString("design", null) } ?: AppDesign.SIMPLE
        val mode = DisplayMode.entries.find { it.name == prefs.getString("mode", null) } ?: DisplayMode.SYSTEM
        val primary = prefs.getString("primary", null)?.takeIf(::validHex) ?: "#6750A4"
        val background = prefs.getString("background", null)?.takeIf(::validHex) ?: "#FFF8F0"
        return Appearance(design, mode, primary, background)
    }
    fun save(value: Appearance) {
        prefs.edit().putString("design", value.design.name).putString("mode", value.mode.name)
            .putString("primary", value.primary).putString("background", value.background).apply()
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
    MaterialTheme(colorScheme = colors, content = content)
}

@Composable
fun AppearanceSettings(appearance: Appearance, onChange: (Appearance) -> Unit) {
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
