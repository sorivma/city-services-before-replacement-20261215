package ru.course.cityservices.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val CityColors = lightColorScheme(
    primary = Color(0xFF0A6863),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFC9F2E7),
    onPrimaryContainer = Color(0xFF064B46),
    secondary = Color(0xFF42605E),
    secondaryContainer = Color(0xFFC9F2E7),
    onSecondaryContainer = Color(0xFF074A47),
    background = Color(0xFFF4F7F6),
    surface = Color.White,
    onSurface = Color(0xFF142F36),
    onBackground = Color(0xFF142F36),
    onSurfaceVariant = Color(0xFF486064),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF2F7F5),
    surfaceContainerHighest = Color(0xFFE7EEEC),
    outline = Color(0xFF6D8583),
    outlineVariant = Color(0xFFDCE6E4)
)

@Composable
fun CityServicesTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = CityColors, content = content)
}
