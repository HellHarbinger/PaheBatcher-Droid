package com.pahebatcher.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pahebatcher.app.R
import com.pahebatcher.app.domain.model.ThemeMode

/*
 * OLED Anime Editorial — Material 3 theme foundation.
 *
 * - Explicit ThemeMode (default DARK) is the source of truth; SYSTEM mode
 *   defers to the platform, LIGHT uses the explicit light ColorScheme
 *   (design spec §2.1).
 * - Every ColorScheme role is mapped explicitly in Color.kt (design spec §2.2)
 *   — no M3 template defaults.
 * - Dynamic color is OFF by default (§2.1); when ON the system scheme replaces
 *   the curated OLED palette (documented in Settings).
 * - Typography (design spec §1.3 / design system §Typography): Space Grotesk
 *   for display/headings/titles, Roboto (system sans) for body/controls/labels,
 *   Roboto Mono with tabular numerals for telemetry (see [MaterialTheme.telemetry]).
 * - Shapes: 8/12/16/24 dp corner family (design system §Shapes).
 */

// ---------------------------------------------------------------------------
// Type families (OFL — bundled in res/font)
// ---------------------------------------------------------------------------

/** Display / headings / titles — geometric editorial face (design spec §1.3). */
val SpaceGrotesk: FontFamily = FontFamily(
    Font(R.font.space_grotesk, FontWeight.W400),
    Font(R.font.space_grotesk, FontWeight.W500),
    Font(R.font.space_grotesk, FontWeight.W600),
    Font(R.font.space_grotesk, FontWeight.W700),
)

/** Telemetry / technical values — tabular numerals at every weight (§1.3). */
val RobotoMono: FontFamily = FontFamily(
    Font(R.font.roboto_mono, FontWeight.W400),
    Font(R.font.roboto_mono, FontWeight.W500),
    Font(R.font.roboto_mono, FontWeight.W600),
)

/** Body / controls / labels — native Android sans (§1.3). */
val AppBodyFontFamily: FontFamily = FontFamily.SansSerif

private val AppTypography = Typography(
    // Display & headings — Space Grotesk (design system type scale)
    displayLarge = TextStyle(
        fontFamily = SpaceGrotesk,
        fontWeight = FontWeight.W700,
        fontSize = 36.sp,
        lineHeight = 42.sp,
        letterSpacing = (-0.5).sp,
    ),
    displayMedium = TextStyle(
        fontFamily = SpaceGrotesk,
        fontWeight = FontWeight.W700,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.25).sp,
    ),
    displaySmall = TextStyle(
        fontFamily = SpaceGrotesk,
        fontWeight = FontWeight.W700,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.25).sp,
    ),
    headlineLarge = TextStyle(
        fontFamily = SpaceGrotesk,
        fontWeight = FontWeight.W600,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.25).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = SpaceGrotesk,
        fontWeight = FontWeight.W600,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.15).sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = SpaceGrotesk,
        fontWeight = FontWeight.W600,
        fontSize = 18.sp,
        lineHeight = 24.sp,
    ),
    // Title — Space Grotesk for page/section titles
    titleLarge = TextStyle(
        fontFamily = SpaceGrotesk,
        fontWeight = FontWeight.W600,
        fontSize = 18.sp,
        lineHeight = 24.sp,
    ),
    // Title — Roboto for content titles (design system title-md / title-sm)
    titleMedium = TextStyle(
        fontFamily = AppBodyFontFamily,
        fontWeight = FontWeight.W500,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.1.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = AppBodyFontFamily,
        fontWeight = FontWeight.W500,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp,
    ),
    // Body — Roboto (design system body-md / body-sm)
    bodyLarge = TextStyle(
        fontFamily = AppBodyFontFamily,
        fontWeight = FontWeight.W400,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.15.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = AppBodyFontFamily,
        fontWeight = FontWeight.W400,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.15.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = AppBodyFontFamily,
        fontWeight = FontWeight.W400,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.2.sp,
    ),
    // Labels — Roboto (design system label-lg / label-md / label-sm)
    labelLarge = TextStyle(
        fontFamily = AppBodyFontFamily,
        fontWeight = FontWeight.W500,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = AppBodyFontFamily,
        fontWeight = FontWeight.W500,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.25.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = AppBodyFontFamily,
        fontWeight = FontWeight.W500,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.4.sp,
    ),
)

/**
 * Roboto Mono telemetry styles (design system `telemetry-md` / `telemetry-sm`):
 * tabular numerals (`tnum`) so live counts, bytes, percentages, speeds, ETAs and
 * episode numbers never jitter horizontally (design spec §1.3).
 */
data class TelemetryTypography(
    val medium: TextStyle,
    val small: TextStyle,
)

private val AppTelemetryTypography = TelemetryTypography(
    medium = TextStyle(
        fontFamily = RobotoMono,
        fontWeight = FontWeight.W500,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontFeatureSettings = "tnum",
    ),
    small = TextStyle(
        fontFamily = RobotoMono,
        fontWeight = FontWeight.W500,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.2.sp,
        fontFeatureSettings = "tnum",
    ),
)

private val LocalTelemetryTypography = staticCompositionLocalOf { AppTelemetryTypography }

/** Telemetry text styles: `MaterialTheme.telemetry.medium` / `.small`. */
val MaterialTheme.telemetry: TelemetryTypography
    @Composable get() = LocalTelemetryTypography.current

private val LocalSemanticColors = staticCompositionLocalOf { DarkSemanticColors }

/** App semantic roles (design spec §2.3): success / warning / disabled. */
val MaterialTheme.semantic: PaheSemanticColors
    @Composable get() = LocalSemanticColors.current

// ---------------------------------------------------------------------------
// Color schemes
// ---------------------------------------------------------------------------

private val DarkColorScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkOnPrimaryContainer,
    secondary = DarkSecondary,
    onSecondary = DarkOnSecondary,
    secondaryContainer = DarkSecondaryContainer,
    onSecondaryContainer = DarkOnSecondaryContainer,
    tertiary = DarkTertiary,
    onTertiary = DarkOnTertiary,
    tertiaryContainer = DarkTertiaryContainer,
    onTertiaryContainer = DarkOnTertiaryContainer,
    background = DarkBackground,
    onBackground = DarkOnBackground,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainerLowest = DarkSurfaceContainerLowest,
    surfaceContainerLow = DarkSurfaceContainerLow,
    surfaceContainer = DarkSurfaceContainer,
    surfaceContainerHigh = DarkSurfaceContainerHigh,
    surfaceContainerHighest = DarkSurfaceContainerHighest,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    inverseSurface = DarkInverseSurface,
    inverseOnSurface = DarkInverseOnSurface,
    inversePrimary = DarkInversePrimary,
    error = DarkError,
    onError = DarkOnError,
    errorContainer = DarkErrorContainer,
    onErrorContainer = DarkOnErrorContainer,
    surfaceTint = DarkPrimary,
)

private val LightColorScheme = lightColorScheme(
    primary = LightPrimary,
    onPrimary = LightOnPrimary,
    primaryContainer = LightPrimaryContainer,
    onPrimaryContainer = LightOnPrimaryContainer,
    secondary = LightSecondary,
    onSecondary = LightOnSecondary,
    secondaryContainer = LightSecondaryContainer,
    onSecondaryContainer = LightOnSecondaryContainer,
    tertiary = LightTertiary,
    onTertiary = LightOnTertiary,
    tertiaryContainer = LightTertiaryContainer,
    onTertiaryContainer = LightOnTertiaryContainer,
    background = LightBackground,
    onBackground = LightOnBackground,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    surfaceContainerLowest = LightSurfaceContainerLowest,
    surfaceContainerLow = LightSurfaceContainerLow,
    surfaceContainer = LightSurfaceContainer,
    surfaceContainerHigh = LightSurfaceContainerHigh,
    surfaceContainerHighest = LightSurfaceContainerHighest,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    inverseSurface = LightInverseSurface,
    inverseOnSurface = LightInverseOnSurface,
    inversePrimary = LightInversePrimary,
    error = LightError,
    onError = LightOnError,
    errorContainer = LightErrorContainer,
    onErrorContainer = LightOnErrorContainer,
    surfaceTint = LightPrimary,
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp), // grouped panels / content cards
    large = RoundedCornerShape(16.dp), // dialogs / standard modal panels
    extraLarge = RoundedCornerShape(24.dp), // modal bottom sheets
)

/**
 * Resolves whether dark colors are in effect for the given [themeMode].
 * Pure with respect to the mode: SYSTEM defers to the platform setting.
 */
@Composable
fun shouldUseDarkColors(themeMode: ThemeMode): Boolean = when (themeMode) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.DARK -> true
    ThemeMode.LIGHT -> false
}

/**
 * App theme (OLED Anime Editorial).
 *
 * @param themeMode explicit mode; **default [ThemeMode.DARK]** — the app opens
 *   dark regardless of the system setting unless the user selects [ThemeMode.SYSTEM].
 * @param dynamicColor OFF by default. When enabled the system wallpaper scheme
 *   replaces the curated palette (documented behavior); semantic success/warning/
 *   disabled roles keep the designed values so status colours never drift.
 */
@Composable
fun PaheBatcherTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val darkTheme = shouldUseDarkColors(themeMode)

    val colorScheme = when {
        dynamicColor -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }

        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = AppShapes,
    ) {
        androidx.compose.runtime.CompositionLocalProvider(
            LocalTelemetryTypography provides AppTelemetryTypography,
            LocalSemanticColors provides if (darkTheme) DarkSemanticColors else LightSemanticColors,
            content = content,
        )
    }
}
