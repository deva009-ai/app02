package com.householdbox.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.householdbox.app.data.ThemePreference

private val Forest = Color(0xFF245B49)
private val DeepForest = Color(0xFF174333)
private val LightForest = Color(0xFFC1E3D3)
private val PaleGreen = Color(0xFFDDECE2)
private val WarmCanvas = Color(0xFFF3F5F2)
private val DarkCanvas = Color(0xFF151B18)

private val LightColors = lightColorScheme(
    primary = Forest,
    onPrimary = Color.White,
    primaryContainer = PaleGreen,
    onPrimaryContainer = DeepForest,
    secondary = Color(0xFF8A6848),
    background = WarmCanvas,
    surface = Color.White,
    surfaceVariant = Color(0xFFE8EDE9),
    onSurfaceVariant = Color(0xFF59665E),
    outline = Color(0xFF89968D),
    outlineVariant = Color(0xFFD5DED7),
)

private val DarkColors = darkColorScheme(
    primary = LightForest,
    onPrimary = Color(0xFF102E23),
    primaryContainer = Color(0xFF2D5946),
    onPrimaryContainer = Color(0xFFD5EBDD),
    secondary = Color(0xFFFFB68C),
    background = DarkCanvas,
    surface = Color(0xFF202824),
    surfaceVariant = Color(0xFF303A34),
    onSurfaceVariant = Color(0xFFC0CCC4),
    outline = Color(0xFF89968D),
    outlineVariant = Color(0xFF414D45),
)

private val HouseholdShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp),
)

@Composable
fun HouseholdBoxTheme(
    themePreference: ThemePreference = ThemePreference.System,
    content: @Composable () -> Unit,
) {
    val useDarkTheme = when (themePreference) {
        ThemePreference.System -> isSystemInDarkTheme()
        ThemePreference.Light -> false
        ThemePreference.Dark -> true
    }
    MaterialTheme(
        colorScheme = if (useDarkTheme) DarkColors else LightColors,
        shapes = HouseholdShapes,
        content = content,
    )
}
