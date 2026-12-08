package com.photoflow.organizer.presentation.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

enum class AppThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

@Immutable
data class PhotoFlowSemanticColors(
    val favorite: Color,
    val favoriteContainer: Color,
    val trash: Color,
    val trashContainer: Color,
    val album: Color,
    val success: Color
)

private val LightSemanticColors = PhotoFlowSemanticColors(
    favorite = FavoriteWarmYellow,
    favoriteContainer = FavoriteWarmYellowContainerLight,
    trash = TrashCoralRed,
    trashContainer = TrashCoralRedContainerLight,
    album = AlbumAccentBlue,
    success = SuccessGreen
)

private val DarkSemanticColors = PhotoFlowSemanticColors(
    favorite = FavoriteWarmYellow,
    favoriteContainer = FavoriteWarmYellowContainerDark,
    trash = TrashCoralRed,
    trashContainer = TrashCoralRedContainerDark,
    album = AlbumAccentBlue,
    success = SuccessGreen
)

val LocalPhotoFlowColors = staticCompositionLocalOf { LightSemanticColors }

private val LightColorScheme = lightColorScheme(
    primary = PurplePrimaryLight,
    onPrimary = OnPurplePrimaryLight,
    primaryContainer = PurpleContainerLight,
    onPrimaryContainer = OnPurpleContainerLight,
    secondary = PurpleSecondaryLight,
    onSecondary = OnPurpleSecondaryLight,
    secondaryContainer = PurpleSecondaryContainerLight,
    onSecondaryContainer = OnPurpleSecondaryContainerLight,
    background = BackgroundLight,
    onBackground = OnSurfaceLight,
    surface = SurfaceLight,
    onSurface = OnSurfaceLight,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = OnSurfaceVariantLight,
    outline = OutlineLight,
    error = TrashCoralRed
)

private val DarkColorScheme = darkColorScheme(
    primary = PurplePrimaryDark,
    onPrimary = OnPurplePrimaryDark,
    primaryContainer = PurpleContainerDark,
    onPrimaryContainer = OnPurpleContainerDark,
    secondary = PurpleSecondaryDark,
    onSecondary = OnPurpleSecondaryDark,
    secondaryContainer = PurpleSecondaryContainerDark,
    onSecondaryContainer = OnPurpleSecondaryContainerDark,
    background = BackgroundDark,
    onBackground = OnSurfaceDark,
    surface = SurfaceDark,
    onSurface = OnSurfaceDark,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = OnSurfaceVariantDark,
    outline = OutlineDark,
    error = TrashCoralRed
)

private val PhotoFlowShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun PhotoFlowTheme(
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
    }

    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val semanticColors = if (darkTheme) DarkSemanticColors else LightSemanticColors

    CompositionLocalProvider(LocalPhotoFlowColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = PhotoFlowTypography,
            shapes = PhotoFlowShapes,
            content = content
        )
    }
}

object PhotoFlowThemeExtras {
    val colors: PhotoFlowSemanticColors
        @Composable
        get() = LocalPhotoFlowColors.current
}
