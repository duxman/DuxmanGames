package com.duxman.bingo.comun

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Tinta = Color(0xFF1B2559)
private val Amarillo = Color(0xFFFFC83D)

private val Claro = lightColorScheme(
    primary = Color(0xFF2B3A8C), onPrimary = Color.White,
    primaryContainer = Color(0xFFDDE2FA), onPrimaryContainer = Tinta,
    secondary = Color(0xFF50597F), onSecondary = Color.White,
    secondaryContainer = Color(0xFFDDE2FA), onSecondaryContainer = Tinta,
    tertiary = Amarillo, onTertiary = Color(0xFF2E2200),
    background = Color(0xFFF3F5FC), onBackground = Tinta,
    surface = Color(0xFFF3F5FC), onSurface = Tinta,
    surfaceVariant = Color(0xFFE2E6F4), onSurfaceVariant = Color(0xFF4A5275),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color.White,
    surfaceContainer = Color(0xFFE9ECF8), surfaceContainerHigh = Color(0xFFE2E6F4),
    surfaceContainerHighest = Color(0xFFDBE0F1),
    outline = Color(0xFF747C9E), outlineVariant = Color(0xFFC6CCE2),
)

private val Oscuro = darkColorScheme(
    primary = Color(0xFFB4C0FF), onPrimary = Color(0xFF101A4F),
    primaryContainer = Color(0xFF333F7D), onPrimaryContainer = Color(0xFFE1E6FF),
    secondary = Color(0xFFBAC2E4), onSecondary = Color(0xFF232C4E),
    secondaryContainer = Color(0xFF333F7D), onSecondaryContainer = Color(0xFFE1E6FF),
    tertiary = Amarillo, onTertiary = Color(0xFF2E2200),
    background = Color(0xFF0F1430), onBackground = Color(0xFFE4E8FA),
    surface = Color(0xFF0F1430), onSurface = Color(0xFFE4E8FA),
    surfaceVariant = Color(0xFF2A3158), onSurfaceVariant = Color(0xFFBDC4E0),
    surfaceContainerLowest = Color(0xFF0B0F26), surfaceContainerLow = Color(0xFF1A2145),
    surfaceContainer = Color(0xFF1D244A), surfaceContainerHigh = Color(0xFF262E57),
    surfaceContainerHighest = Color(0xFF303965),
    outline = Color(0xFF8A93B8), outlineVariant = Color(0xFF3B4470),
)

@Composable
fun TemaBingo(oscuro: Boolean = isSystemInDarkTheme(), contenido: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (oscuro) Oscuro else Claro, content = contenido)
}

/** Cada decena tiene su color de bola, como en los bombos de verdad. */
fun colorDeBola(numero: Int): Color = when (if (numero == 90) 8 else numero / 10) {
    0 -> Color(0xFFC62F3B); 1 -> Color(0xFF2563C4); 2 -> Color(0xFF17804E)
    3 -> Color(0xFFB4570A); 4 -> Color(0xFF7A3CB8); 5 -> Color(0xFF0B7A8C)
    6 -> Color(0xFFB82D7C); 7 -> Color(0xFF5B6300); else -> Color(0xFF3E4A6B)
}
