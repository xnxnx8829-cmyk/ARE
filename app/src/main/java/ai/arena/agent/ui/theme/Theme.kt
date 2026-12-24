package ai.arena.agent.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Arena palette: warm charcoal surfaces (Claude Code spirit) with an
// electric Arena violet primary and a teal voice accent.
val ArenaViolet = Color(0xFF8B7CFF)
val ArenaVioletDark = Color(0xFF6C5CE7)
val ArenaTeal = Color(0xFF2DD4BF)
val ArenaCoral = Color(0xFFFB923C)
val ArenaAmber = Color(0xFFFBBF24)

private val DarkColors = darkColorScheme(
    primary = ArenaViolet,
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFF2A2547),
    onPrimaryContainer = Color(0xFFDCD6FF),
    secondary = ArenaTeal,
    secondaryContainer = Color(0xFF0F2E2A),
    onSecondaryContainer = Color(0xFF99F6E4),
    tertiary = ArenaCoral,
    background = Color(0xFF0E0E11),
    surface = Color(0xFF17171C),
    surfaceVariant = Color(0xFF22222A),
    onBackground = Color(0xFFF3F1FF),
    onSurface = Color(0xFFF3F1FF),
    onSurfaceVariant = Color(0xFFB9B6C9),
    outline = Color(0xFF35353F),
    error = Color(0xFFFF8A80),
)

private val LightColors = lightColorScheme(
    primary = ArenaVioletDark,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE6E1FF),
    onPrimaryContainer = Color(0xFF221B52),
    secondary = Color(0xFF0F766E),
    background = Color(0xFFF7F6FA),
    surface = Color.White,
    surfaceVariant = Color(0xFFECEAF2),
    onBackground = Color(0xFF1B1A22),
    onSurface = Color(0xFF1B1A22),
    onSurfaceVariant = Color(0xFF5B5870),
    outline = Color(0xFFD8D4E6),
)

@Composable
fun ArenaAgentTheme(themeMode: String = "dark", content: @Composable () -> Unit) {
    val dark = when (themeMode) {
        "light" -> false
        "system" -> isSystemInDarkTheme()
        else -> true
    }
    MaterialTheme(
        colorScheme = if (dark) DarkColors else LightColors,
        content = content,
    )
}
