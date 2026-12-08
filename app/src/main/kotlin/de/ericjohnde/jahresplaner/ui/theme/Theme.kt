package de.ericjohnde.jahresplaner.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

data class DayPalette(
    val office: Color,
    val weekend: Color,
    val partTime: Color,
    val holiday: Color,
    val vacation: Color,
    val ausgleich: Color,
    val home: Color,
    val trip: Color,
    val flex: Color,
    val sick: Color,
    val ink: Color,
    val muted: Color,
    val today: Color,
    val deMarker: Color,
    val school: Color,
    val bank: Color,
    val purchase: Color,
)

private val Paper = Color(0xFFF3EEE4)
private val Ink = Color(0xFF1E1A16)
private val Moss = Color(0xFF2C5E52)
private val Terracotta = Color(0xFF9C3B2E)

private val LightDays = DayPalette(
    office = Color(0xFFFFFBF5),
    weekend = Color(0xFFE7E1D6),
    partTime = Color(0xFFE4DDD0),
    holiday = Color(0xFFF3E2C4),
    vacation = Color(0xFFF0D2CB),
    ausgleich = Color(0xFFDCE8E3),
    home = Color(0xFFD5E4DF),
    trip = Color(0xFFD9E0F0),
    flex = Color(0xFFE8E0D2),
    sick = Color(0xFFE5E0DA),
    ink = Ink,
    muted = Color(0xFF6E655C),
    today = Moss,
    deMarker = Moss,
    school = Color(0xFF3D5A80),
    bank = Color(0xFFE4D2A0),
    purchase = Color(0xFFDDD4F0),
)

private val DarkDays = DayPalette(
    office = Color(0xFF221F1B),
    weekend = Color(0xFF2A2723),
    partTime = Color(0xFF2E2A26),
    holiday = Color(0xFF4A3A22),
    vacation = Color(0xFF5A332C),
    ausgleich = Color(0xFF243833),
    home = Color(0xFF1E3832),
    trip = Color(0xFF243044),
    flex = Color(0xFF3A342C),
    sick = Color(0xFF332E2A),
    ink = Paper,
    muted = Color(0xFFB7AFA4),
    today = Color(0xFFE7C27A),
    deMarker = Color(0xFFE7C27A),
    school = Color(0xFF9BB4D4),
    bank = Color(0xFF5C4A28),
    purchase = Color(0xFF3C3454),
)

val LocalDayPalette = staticCompositionLocalOf { LightDays }

@Composable
fun JahresplanerTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val scheme = if (dark) {
        darkColorScheme(
            primary = Color(0xFF8FBFB2),
            onPrimary = Color(0xFF10211C),
            secondary = Color(0xFFE7A196),
            background = Color(0xFF161411),
            surface = Color(0xFF221F1B),
            onBackground = Paper,
            onSurface = Paper,
            outline = Color(0xFF3A342C),
        )
    } else {
        lightColorScheme(
            primary = Moss,
            onPrimary = Paper,
            secondary = Terracotta,
            background = Paper,
            surface = Color(0xFFFFFBF5),
            onBackground = Ink,
            onSurface = Ink,
            outline = Color(0xFFD9D0C3),
        )
    }
    CompositionLocalProvider(LocalDayPalette provides if (dark) DarkDays else LightDays) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
