package es.jpe.seriesly.ui.theme

import android.app.Activity
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import es.jpe.seriesly.domain.model.AppearanceMode
import es.jpe.seriesly.domain.model.ThemePaletteId

val LocalSerieslyColors = staticCompositionLocalOf<ExtendedThemeColors> {
    paletteFor(ThemePaletteId.ORIGINAL).darkExtended
}

val LocalSerieslyDarkMode = staticCompositionLocalOf { true }

val SerieslyShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

object SerieslyThemeDefaults {
    val extendedColors: ExtendedThemeColors
        @Composable
        @ReadOnlyComposable
        get() = LocalSerieslyColors.current

    val isDark: Boolean
        @Composable
        @ReadOnlyComposable
        get() = LocalSerieslyDarkMode.current
}

@Composable
fun SerieslyTheme(
    paletteId: ThemePaletteId = ThemePaletteId.ORIGINAL,
    appearanceMode: AppearanceMode = AppearanceMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (appearanceMode) {
        AppearanceMode.SYSTEM -> systemDark
        AppearanceMode.LIGHT -> false
        AppearanceMode.DARK -> true
    }

    val palette = paletteFor(paletteId)
    val targetScheme = if (useDark) palette.darkScheme else palette.lightScheme
    val targetExtended = if (useDark) palette.darkExtended else palette.lightExtended

    // Transición suave de los colores principales al cambiar de paleta o modo
    val animSpec = tween<Color>(durationMillis = 260)
    val animatedScheme = ColorScheme(
        primary = animateColorAsState(targetScheme.primary, animSpec, label = "primary").value,
        onPrimary = animateColorAsState(targetScheme.onPrimary, animSpec, label = "onPrimary").value,
        primaryContainer = animateColorAsState(targetScheme.primaryContainer, animSpec, label = "primaryContainer").value,
        onPrimaryContainer = animateColorAsState(targetScheme.onPrimaryContainer, animSpec, label = "onPrimaryContainer").value,
        inversePrimary = animateColorAsState(targetScheme.inversePrimary, animSpec, label = "inversePrimary").value,
        secondary = animateColorAsState(targetScheme.secondary, animSpec, label = "secondary").value,
        onSecondary = animateColorAsState(targetScheme.onSecondary, animSpec, label = "onSecondary").value,
        secondaryContainer = animateColorAsState(targetScheme.secondaryContainer, animSpec, label = "secondaryContainer").value,
        onSecondaryContainer = animateColorAsState(targetScheme.onSecondaryContainer, animSpec, label = "onSecondaryContainer").value,
        tertiary = animateColorAsState(targetScheme.tertiary, animSpec, label = "tertiary").value,
        onTertiary = animateColorAsState(targetScheme.onTertiary, animSpec, label = "onTertiary").value,
        tertiaryContainer = animateColorAsState(targetScheme.tertiaryContainer, animSpec, label = "tertiaryContainer").value,
        onTertiaryContainer = animateColorAsState(targetScheme.onTertiaryContainer, animSpec, label = "onTertiaryContainer").value,
        background = animateColorAsState(targetScheme.background, animSpec, label = "background").value,
        onBackground = animateColorAsState(targetScheme.onBackground, animSpec, label = "onBackground").value,
        surface = animateColorAsState(targetScheme.surface, animSpec, label = "surface").value,
        onSurface = animateColorAsState(targetScheme.onSurface, animSpec, label = "onSurface").value,
        surfaceVariant = animateColorAsState(targetScheme.surfaceVariant, animSpec, label = "surfaceVariant").value,
        onSurfaceVariant = animateColorAsState(targetScheme.onSurfaceVariant, animSpec, label = "onSurfaceVariant").value,
        surfaceTint = animateColorAsState(targetScheme.surfaceTint, animSpec, label = "surfaceTint").value,
        inverseSurface = animateColorAsState(targetScheme.inverseSurface, animSpec, label = "inverseSurface").value,
        inverseOnSurface = animateColorAsState(targetScheme.inverseOnSurface, animSpec, label = "inverseOnSurface").value,
        error = animateColorAsState(targetScheme.error, animSpec, label = "error").value,
        onError = animateColorAsState(targetScheme.onError, animSpec, label = "onError").value,
        errorContainer = animateColorAsState(targetScheme.errorContainer, animSpec, label = "errorContainer").value,
        onErrorContainer = animateColorAsState(targetScheme.onErrorContainer, animSpec, label = "onErrorContainer").value,
        outline = animateColorAsState(targetScheme.outline, animSpec, label = "outline").value,
        outlineVariant = animateColorAsState(targetScheme.outlineVariant, animSpec, label = "outlineVariant").value,
        scrim = targetScheme.scrim,
        surfaceBright = animateColorAsState(targetScheme.surfaceBright, animSpec, label = "surfaceBright").value,
        surfaceDim = animateColorAsState(targetScheme.surfaceDim, animSpec, label = "surfaceDim").value,
        surfaceContainer = animateColorAsState(targetScheme.surfaceContainer, animSpec, label = "surfaceContainer").value,
        surfaceContainerHigh = animateColorAsState(targetScheme.surfaceContainerHigh, animSpec, label = "surfaceContainerHigh").value,
        surfaceContainerHighest = animateColorAsState(targetScheme.surfaceContainerHighest, animSpec, label = "surfaceContainerHighest").value,
        surfaceContainerLow = animateColorAsState(targetScheme.surfaceContainerLow, animSpec, label = "surfaceContainerLow").value,
        surfaceContainerLowest = animateColorAsState(targetScheme.surfaceContainerLowest, animSpec, label = "surfaceContainerLowest").value
    )

    val animatedExtended = ExtendedThemeColors(
        statusPendienteBg = animateColorAsState(targetExtended.statusPendienteBg, animSpec, label = "pBg").value,
        statusPendienteFg = animateColorAsState(targetExtended.statusPendienteFg, animSpec, label = "pFg").value,
        statusViendoBg = animateColorAsState(targetExtended.statusViendoBg, animSpec, label = "vBg").value,
        statusViendoFg = animateColorAsState(targetExtended.statusViendoFg, animSpec, label = "vFg").value,
        statusVistaBg = animateColorAsState(targetExtended.statusVistaBg, animSpec, label = "viBg").value,
        statusVistaFg = animateColorAsState(targetExtended.statusVistaFg, animSpec, label = "viFg").value,
        glowPendiente = animateColorAsState(targetExtended.glowPendiente, animSpec, label = "gP").value,
        glowViendo = animateColorAsState(targetExtended.glowViendo, animSpec, label = "gV").value,
        glowVista = animateColorAsState(targetExtended.glowVista, animSpec, label = "gVi").value,
        inListBg = animateColorAsState(targetExtended.inListBg, animSpec, label = "inBg").value,
        inListFg = animateColorAsState(targetExtended.inListFg, animSpec, label = "inFg").value,
        ratingAccent = animateColorAsState(targetExtended.ratingAccent, animSpec, label = "rating").value
    )

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = !useDark
            insetsController.isAppearanceLightNavigationBars = !useDark
        }
    }

    CompositionLocalProvider(
        LocalSerieslyColors provides animatedExtended,
        LocalSerieslyDarkMode provides useDark
    ) {
        MaterialTheme(
            colorScheme = animatedScheme,
            typography = SerieslyTypography,
            shapes = SerieslyShapes,
            content = content
        )
    }
}
