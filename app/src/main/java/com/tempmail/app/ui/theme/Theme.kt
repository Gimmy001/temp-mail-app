package com.tempmail.app.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class GhostGlassTokens(
    val isDark: Boolean,
    val bgTop: Color,
    val bgMid: Color,
    val bgBottom: Color,
    val orbPink: Color,
    val orbLavender: Color,
    val orbGlow: Color,
    val glassSurface: Color,
    val glassSurfaceStrong: Color,
    val glassBorder: Color,
    val glassHighlight: Color,
    val glassPill: Color,
    val navIndicator: Color,
    val accentPink: Color,
    val accentLavender: Color,
    val otpContainer: Color,
    val otpContent: Color,
    val splashOverlay: Color,
    val proGradientStart: Color,
    val proGradientEnd: Color,
)

private val LightGlassTokens = GhostGlassTokens(
    isDark = false,
    bgTop = Color(0xFFFFEBF4),
    bgMid = Color(0xFFF6EEFF),
    bgBottom = Color(0xFFFFF5F9),
    orbPink = Color(0x88FF9EC9),
    orbLavender = Color(0x78C8B2FF),
    orbGlow = Color(0x66FFD1E8),
    glassSurface = Color(0xB8FFFFFF),
    glassSurfaceStrong = Color(0xDCFFFFFF),
    glassBorder = Color(0xB3FFFFFF),
    glassHighlight = Color(0xE6FFFFFF),
    glassPill = Color(0xC2FFE4F2),
    navIndicator = Color(0xE8FFFFFF),
    accentPink = Color(0xFFD9468F),
    accentLavender = Color(0xFF9368E6),
    otpContainer = Color(0xFFFFE0F0),
    otpContent = Color(0xFF831843),
    splashOverlay = Color(0xFF241029),
    proGradientStart = Color(0xFFEC4899),
    proGradientEnd = Color(0xFF9368E6),
)

private val DarkGlassTokens = GhostGlassTokens(
    isDark = true,
    bgTop = Color(0xFF1D0D20),
    bgMid = Color(0xFF150E24),
    bgBottom = Color(0xFF100814),
    orbPink = Color(0x66B8286B),
    orbLavender = Color(0x5A5B36A8),
    orbGlow = Color(0x44FF5DA8),
    glassSurface = Color(0x9E2B1530),
    glassSurfaceStrong = Color(0xCC351B3B),
    glassBorder = Color(0x66FF9DCE),
    glassHighlight = Color(0x88FFD4EB),
    glassPill = Color(0xAA431B3C),
    navIndicator = Color(0xC854274C),
    accentPink = Color(0xFFFF79B9),
    accentLavender = Color(0xFFC4A7FF),
    otpContainer = Color(0xFF5A1638),
    otpContent = Color(0xFFFFD8EA),
    splashOverlay = Color(0xFF241029),
    proGradientStart = Color(0xFFDB2777),
    proGradientEnd = Color(0xFF7C3AED),
)

val LocalGhostGlass = staticCompositionLocalOf { LightGlassTokens }

private val LightColorScheme = lightColorScheme(
    primary = RosePrimaryLight,
    onPrimary = RoseOnPrimaryLight,
    primaryContainer = RosePrimaryContainerLight,
    onPrimaryContainer = RoseOnPrimaryContainerLight,
    secondary = LavenderSecondaryLight,
    onSecondary = LavenderOnSecondaryLight,
    secondaryContainer = LavenderContainerLight,
    onSecondaryContainer = LavenderOnContainerLight,
    background = BlushBackgroundLight,
    onBackground = BlushOnSurfaceLight,
    surface = BlushSurfaceLight,
    onSurface = BlushOnSurfaceLight,
    surfaceVariant = BlushSurfaceVariantLight,
    onSurfaceVariant = BlushOnSurfaceVariantLight,
    outline = BlushOutlineLight,
    outlineVariant = BlushOutlineVariantLight,
    error = DangerRed,
    errorContainer = DangerContainerLight,
    onErrorContainer = DangerRed,
)

private val DarkColorScheme = darkColorScheme(
    primary = BerryPrimaryDark,
    onPrimary = BerryOnPrimaryDark,
    primaryContainer = BerryPrimaryContainerDark,
    onPrimaryContainer = BerryOnPrimaryContainerDark,
    secondary = LavenderSecondaryDark,
    onSecondary = LavenderOnSecondaryDark,
    secondaryContainer = LavenderContainerDark,
    onSecondaryContainer = LavenderOnContainerDark,
    background = ObsidianBackgroundDark,
    onBackground = ObsidianOnSurfaceDark,
    surface = ObsidianSurfaceDark,
    onSurface = ObsidianOnSurfaceDark,
    surfaceVariant = ObsidianSurfaceVariantDark,
    onSurfaceVariant = ObsidianOnSurfaceVariantDark,
    outline = ObsidianOutlineDark,
    outlineVariant = ObsidianOutlineVariantDark,
    error = DangerRedDark,
    errorContainer = DangerContainerDark,
    onErrorContainer = DangerRedDark,
)

@Composable
fun TempMailTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val targetScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val targetGlass = if (darkTheme) DarkGlassTokens else LightGlassTokens
    val spec = tween<Color>(durationMillis = 420)

    val animatedScheme = targetScheme.copy(
        primary = animateColorAsState(targetScheme.primary, spec, label = "primary").value,
        onPrimary = animateColorAsState(targetScheme.onPrimary, spec, label = "onPrimary").value,
        primaryContainer = animateColorAsState(targetScheme.primaryContainer, spec, label = "primaryContainer").value,
        onPrimaryContainer = animateColorAsState(targetScheme.onPrimaryContainer, spec, label = "onPrimaryContainer").value,
        secondary = animateColorAsState(targetScheme.secondary, spec, label = "secondary").value,
        background = animateColorAsState(targetScheme.background, spec, label = "background").value,
        onBackground = animateColorAsState(targetScheme.onBackground, spec, label = "onBackground").value,
        surface = animateColorAsState(targetScheme.surface, spec, label = "surface").value,
        onSurface = animateColorAsState(targetScheme.onSurface, spec, label = "onSurface").value,
        surfaceVariant = animateColorAsState(targetScheme.surfaceVariant, spec, label = "surfaceVariant").value,
        onSurfaceVariant = animateColorAsState(targetScheme.onSurfaceVariant, spec, label = "onSurfaceVariant").value,
        outline = animateColorAsState(targetScheme.outline, spec, label = "outline").value,
        outlineVariant = animateColorAsState(targetScheme.outlineVariant, spec, label = "outlineVariant").value,
    )

    val animatedGlass = GhostGlassTokens(
        isDark = darkTheme,
        bgTop = animateColorAsState(targetGlass.bgTop, spec, label = "bgTop").value,
        bgMid = animateColorAsState(targetGlass.bgMid, spec, label = "bgMid").value,
        bgBottom = animateColorAsState(targetGlass.bgBottom, spec, label = "bgBottom").value,
        orbPink = animateColorAsState(targetGlass.orbPink, spec, label = "orbPink").value,
        orbLavender = animateColorAsState(targetGlass.orbLavender, spec, label = "orbLavender").value,
        orbGlow = animateColorAsState(targetGlass.orbGlow, spec, label = "orbGlow").value,
        glassSurface = animateColorAsState(targetGlass.glassSurface, spec, label = "glassSurface").value,
        glassSurfaceStrong = animateColorAsState(targetGlass.glassSurfaceStrong, spec, label = "glassSurfaceStrong").value,
        glassBorder = animateColorAsState(targetGlass.glassBorder, spec, label = "glassBorder").value,
        glassHighlight = animateColorAsState(targetGlass.glassHighlight, spec, label = "glassHighlight").value,
        glassPill = animateColorAsState(targetGlass.glassPill, spec, label = "glassPill").value,
        navIndicator = animateColorAsState(targetGlass.navIndicator, spec, label = "navIndicator").value,
        accentPink = animateColorAsState(targetGlass.accentPink, spec, label = "accentPink").value,
        accentLavender = animateColorAsState(targetGlass.accentLavender, spec, label = "accentLavender").value,
        otpContainer = animateColorAsState(targetGlass.otpContainer, spec, label = "otpContainer").value,
        otpContent = animateColorAsState(targetGlass.otpContent, spec, label = "otpContent").value,
        splashOverlay = animateColorAsState(targetGlass.splashOverlay, spec, label = "splashOverlay").value,
        proGradientStart = animateColorAsState(targetGlass.proGradientStart, spec, label = "proGradientStart").value,
        proGradientEnd = animateColorAsState(targetGlass.proGradientEnd, spec, label = "proGradientEnd").value,
    )

    CompositionLocalProvider(
        LocalGhostGlass provides animatedGlass,
        LocalContentColor provides animatedScheme.onSurface,
    ) {
        MaterialTheme(
            colorScheme = animatedScheme,
            typography = TempMailTypography,
            content = content,
        )
    }
}
