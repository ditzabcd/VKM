package com.ditz.vkm.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.ditz.vkm.ui.viewmodel.AppTheme

private val DarkColors = darkColorScheme(
    primary = Color(0xFF81C784),
    onPrimary = Color(0xFF0A1F0C),
    primaryContainer = Color(0xFF1F3322),
    onPrimaryContainer = Color(0xFFC8E6C9),
    secondary = Color(0xFF9E9E9E),
    background = Color(0xFF121212),
    onBackground = Color(0xFFE6E6E6),
    surface = Color(0xFF121212),
    onSurface = Color(0xFFE6E6E6),
    surfaceContainer = Color(0xFF1E1E1E),
    surfaceContainerLow = Color(0xFF1A1A1A),
    surfaceVariant = Color(0xFF2A2A2A),
    onSurfaceVariant = Color(0xFFAAAAAA),
    outline = Color(0xFF555555)
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF2E7D32),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD7EFD9),
    onPrimaryContainer = Color(0xFF0A1F0C),
    secondary = Color(0xFF616161),
    background = Color(0xFFFAFAFA),
    onBackground = Color(0xFF1B1B1B),
    surface = Color(0xFFFAFAFA),
    onSurface = Color(0xFF1B1B1B),
    surfaceContainer = Color(0xFFF0F0F0),
    surfaceContainerLow = Color(0xFFF5F5F5),
    surfaceVariant = Color(0xFFE4E4E4),
    onSurfaceVariant = Color(0xFF555555),
    outline = Color(0xFFBBBBBB)
)

@Composable
fun MKMTheme(
    appTheme: AppTheme = AppTheme.SYSTEM,
    content: @Composable () -> Unit
) {
    val darkTheme = when (appTheme) {
        AppTheme.SYSTEM, AppTheme.DYNAMIC -> isSystemInDarkTheme()
        AppTheme.LIGHT, AppTheme.NORD_LIGHT, AppTheme.GRUVBOX_LIGHT,
        AppTheme.SOLARIZED_LIGHT, AppTheme.ONE_LIGHT -> false
        else -> true
    }
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = Typography,
        content = content
    )
}
