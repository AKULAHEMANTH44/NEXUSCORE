package com.example.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.CoreMode
import com.example.data.ThemeMode

@Immutable
data class NexusAccentPalette(
    val isDark: Boolean,
    val corePrimary: Color,
    val coreBright: Color,
    val coreSecondary: Color,
    val coreGlow: Color,
    val panelBorder: Color,
    val panelSurface: Color,
    val success: Color,
    val warning: Color,
    val critical: Color,
    val syncing: Color,
    val standby: Color
)

val LocalNexusPalette = staticCompositionLocalOf {
    NexusAccentPalette(
        isDark = true,
        corePrimary = CyanCore,
        coreBright = CyanBright,
        coreSecondary = GoldVortex,
        coreGlow = CyanCore.copy(alpha = 0.25f),
        panelBorder = ObsidianBorder,
        panelSurface = ObsidianCard,
        success = StatusOperational,
        warning = StatusWarning,
        critical = StatusCritical,
        syncing = StatusSyncing,
        standby = StatusStandby
    )
}

private val NexusShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
private fun animateThemeColor(target: Color, label: String): Color {
    val color by animateColorAsState(
        targetValue = target,
        animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
        label = label
    )
    return color
}

@Composable
fun NexusCoreTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    coreMode: CoreMode = CoreMode.CYAN,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    val isGold = coreMode == CoreMode.GOLD

    val targetColorScheme: ColorScheme = if (isDark) {
        darkColorScheme(
            primary = if (isGold) GoldVortex else CyanCore,
            onPrimary = VoidBlack,
            primaryContainer = if (isGold) GoldMuted else CyanMuted,
            onPrimaryContainer = if (isGold) GoldBright else CyanBright,
            secondary = if (isGold) CyanCore else GoldVortex,
            onSecondary = VoidBlack,
            secondaryContainer = ObsidianElevated,
            onSecondaryContainer = Color(0xFFDCEBFF),
            tertiary = StatusSyncing,
            background = VoidBlack,
            onBackground = Color(0xFFEAF3FF),
            surface = ObsidianSurface,
            onSurface = Color(0xFFEAF3FF),
            surfaceVariant = ObsidianCard,
            onSurfaceVariant = Color(0xFF93ADC9),
            surfaceContainerLowest = VoidBlack,
            surfaceContainerLow = ObsidianSurface,
            surfaceContainer = ObsidianCard,
            surfaceContainerHigh = ObsidianElevated,
            surfaceContainerHighest = Color(0xFF192D47),
            outline = ObsidianBorder,
            outlineVariant = ObsidianBorder.copy(alpha = 0.5f),
            error = StatusCritical,
            onError = VoidBlack
        )
    } else {
        lightColorScheme(
            primary = if (isGold) GoldLightPrimary else CyanLightPrimary,
            onPrimary = Color.White,
            primaryContainer = if (isGold) GoldLightContainer else CyanLightContainer,
            onPrimaryContainer = InkNavy,
            secondary = if (isGold) CyanLightPrimary else GoldLightPrimary,
            onSecondary = Color.White,
            secondaryContainer = FrostElevated,
            onSecondaryContainer = InkNavy,
            tertiary = StatusSyncing,
            background = FrostBackground,
            onBackground = InkNavy,
            surface = FrostSurface,
            onSurface = InkNavy,
            surfaceVariant = FrostElevated,
            onSurfaceVariant = InkSlate,
            surfaceContainerLowest = Color.White,
            surfaceContainerLow = FrostCard,
            surfaceContainer = FrostSurface,
            surfaceContainerHigh = FrostElevated,
            surfaceContainerHighest = Color(0xFFDFE9F4),
            outline = FrostBorder,
            outlineVariant = FrostBorder.copy(alpha = 0.6f),
            error = StatusCriticalLight,
            onError = Color.White
        )
    }

    val animatedColorScheme = targetColorScheme.copy(
        primary = animateThemeColor(targetColorScheme.primary, "primary"),
        onPrimary = animateThemeColor(targetColorScheme.onPrimary, "onPrimary"),
        primaryContainer = animateThemeColor(targetColorScheme.primaryContainer, "primaryContainer"),
        onPrimaryContainer = animateThemeColor(targetColorScheme.onPrimaryContainer, "onPrimaryContainer"),
        secondary = animateThemeColor(targetColorScheme.secondary, "secondary"),
        background = animateThemeColor(targetColorScheme.background, "background"),
        onBackground = animateThemeColor(targetColorScheme.onBackground, "onBackground"),
        surface = animateThemeColor(targetColorScheme.surface, "surface"),
        onSurface = animateThemeColor(targetColorScheme.onSurface, "onSurface"),
        surfaceVariant = animateThemeColor(targetColorScheme.surfaceVariant, "surfaceVariant"),
        onSurfaceVariant = animateThemeColor(targetColorScheme.onSurfaceVariant, "onSurfaceVariant"),
        surfaceContainerLowest = animateThemeColor(targetColorScheme.surfaceContainerLowest, "scLowest"),
        surfaceContainerLow = animateThemeColor(targetColorScheme.surfaceContainerLow, "scLow"),
        surfaceContainer = animateThemeColor(targetColorScheme.surfaceContainer, "sc"),
        surfaceContainerHigh = animateThemeColor(targetColorScheme.surfaceContainerHigh, "scHigh"),
        surfaceContainerHighest = animateThemeColor(targetColorScheme.surfaceContainerHighest, "scHighest"),
        outline = animateThemeColor(targetColorScheme.outline, "outline"),
        outlineVariant = animateThemeColor(targetColorScheme.outlineVariant, "outlineVariant"),
        error = animateThemeColor(targetColorScheme.error, "error")
    )

    val targetAccent = if (isDark) {
        NexusAccentPalette(
            isDark = true,
            corePrimary = if (isGold) GoldVortex else CyanCore,
            coreBright = if (isGold) GoldBright else CyanBright,
            coreSecondary = if (isGold) CyanCore else GoldVortex,
            coreGlow = (if (isGold) GoldVortex else CyanCore).copy(alpha = 0.28f),
            panelBorder = (if (isGold) GoldVortex else CyanCore).copy(alpha = 0.28f),
            panelSurface = ObsidianCard.copy(alpha = 0.92f),
            success = StatusOperational,
            warning = StatusWarning,
            critical = StatusCritical,
            syncing = StatusSyncing,
            standby = StatusStandby
        )
    } else {
        NexusAccentPalette(
            isDark = false,
            corePrimary = if (isGold) GoldLightPrimary else CyanLightPrimary,
            coreBright = if (isGold) GoldVortex else CyanCore,
            coreSecondary = if (isGold) CyanLightPrimary else GoldLightPrimary,
            coreGlow = (if (isGold) GoldVortex else CyanCore).copy(alpha = 0.16f),
            panelBorder = FrostBorder,
            panelSurface = FrostSurface,
            success = StatusOperationalLight,
            warning = GoldLightPrimary,
            critical = StatusCriticalLight,
            syncing = CyanLightPrimary,
            standby = InkSlate
        )
    }

    val animatedAccent = targetAccent.copy(
        corePrimary = animateThemeColor(targetAccent.corePrimary, "corePrimary"),
        coreBright = animateThemeColor(targetAccent.coreBright, "coreBright"),
        coreSecondary = animateThemeColor(targetAccent.coreSecondary, "coreSecondary"),
        coreGlow = animateThemeColor(targetAccent.coreGlow, "coreGlow"),
        panelBorder = animateThemeColor(targetAccent.panelBorder, "panelBorder"),
        panelSurface = animateThemeColor(targetAccent.panelSurface, "panelSurface"),
        success = animateThemeColor(targetAccent.success, "success"),
        warning = animateThemeColor(targetAccent.warning, "warning"),
        critical = animateThemeColor(targetAccent.critical, "critical"),
        syncing = animateThemeColor(targetAccent.syncing, "syncing"),
        standby = animateThemeColor(targetAccent.standby, "standby")
    )

    CompositionLocalProvider(LocalNexusPalette provides animatedAccent) {
        MaterialTheme(
            colorScheme = animatedColorScheme,
            typography = NexusTypography,
            shapes = NexusShapes,
            content = content
        )
    }
}
