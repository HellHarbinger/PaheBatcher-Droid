package com.pahebatcher.app.ui.theme

import androidx.compose.ui.graphics.Color

/*
 * OLED Anime Editorial palette — "PaheBatcher Android — Final Jetpack Compose
 * UI & Design System Specification" §2 (ColorScheme role mapping) and §2.3
 * (app-specific semantic extensions).
 *
 * - Root dark screens anchor on true OLED #000000 with the four stepped
 *   deep-navy surfaces (#09090F → #11111A → #191923 → #242431), 1dp hairline
 *   dividers (#292934), primary text #F5F5FA and secondary text #A1A1B0.
 * - Five accents only: violet #A78BFA (primary), blue #579BFF (secondary),
 *   cyan #4DE4E8 (tertiary/telemetry), lime #C6F36B (success, status only),
 *   coral #FF647C (error). Warning is amber #FBBF24.
 * - Every on-color pair is validated against WCAG 2.1 by ColorContrastTest:
 *   >= 4.5:1 for normal text pairs, >= 3:1 for UI boundaries (outline vs
 *   surfaces/containers).
 *
 * OWNERSHIP (audit L-8): this file defines the Material 3 ColorScheme ROLES
 * for both themes; [StitchTonal] owns the mockup's tonal STEPS. A handful of
 * hex values are intentionally identical across the two (e.g. `DarkOutline` ==
 * `StitchTonal.TextTertiary`, `LightPrimary` == `StitchTonal.Primary40`) —
 * independent tokens that trace to the same design reference. That equality
 * is pinned by `StitchPaletteDriftTest` so neither side can drift silently;
 * change a value there consciously, never by accident.
 */

// ---------------------------------------------------------------------------
// Dark scheme (OLED default) — §2.2
// ---------------------------------------------------------------------------

// Brand accent (primary actions, active nav, selection)
val DarkPrimary = Color(0xFFA78BFA) // violet
val DarkOnPrimary = Color(0xFF09090F)
val DarkPrimaryContainer = Color(0xFF1F1933)
val DarkOnPrimaryContainer = Color(0xFFD8CCFF)

// Supporting accent (secondary actions, links, watchlist badges)
val DarkSecondary = Color(0xFF579BFF) // electric blue
val DarkOnSecondary = Color(0xFF09090F)
val DarkSecondaryContainer = Color(0xFF111E33)
val DarkOnSecondaryContainer = Color(0xFFA8CBFF)

// Telemetry accent (resolving/downloading telemetry, technical tags)
val DarkTertiary = Color(0xFF4DE4E8) // cyan
val DarkOnTertiary = Color(0xFF09090F)
val DarkTertiaryContainer = Color(0xFF0E2429)
val DarkOnTertiaryContainer = Color(0xFF8CF0F3)

// Root background / surface (true OLED black)
val DarkBackground = Color(0xFF000000)
val DarkOnBackground = Color(0xFFF5F5FA)
val DarkSurface = Color(0xFF09090F)
val DarkOnSurface = Color(0xFFF5F5FA)

// Raised panel (Surface3)
val DarkSurfaceVariant = Color(0xFF191923)
val DarkOnSurfaceVariant = Color(0xFFA1A1B0) // secondary text

// Surface container ladder (stepped OLED surfaces)
val DarkSurfaceContainerLowest = Color(0xFF000000)
val DarkSurfaceContainerLow = Color(0xFF09090F)
val DarkSurfaceContainer = Color(0xFF11111A)
val DarkSurfaceContainerHigh = Color(0xFF191923)
val DarkSurfaceContainerHighest = Color(0xFF242431)

// Borders / hairlines (outline = tertiary text + focus outlines)
val DarkOutline = Color(0xFF828294)
val DarkOutlineVariant = Color(0xFF292934) // 1dp hairline dividers

// Inverse (snackbar)
val DarkInverseSurface = Color(0xFFE8ECF8)
val DarkInverseOnSurface = Color(0xFF0B1020)
val DarkInversePrimary = Color(0xFF6250D4)

// Error — hot coral (failures, destructive confirmations)
val DarkError = Color(0xFFFF647C)
val DarkOnError = Color(0xFF09090F)
val DarkErrorContainer = Color(0xFF2B1219)
val DarkOnErrorContainer = Color(0xFFFF94A5)

// ---------------------------------------------------------------------------
// Light scheme — §2.2
// ---------------------------------------------------------------------------

val LightPrimary = Color(0xFF674BB5)
val LightOnPrimary = Color(0xFFFFFFFF)
val LightPrimaryContainer = Color(0xFFE8DDFF)
val LightOnPrimaryContainer = Color(0xFF21005E)

val LightSecondary = Color(0xFF005DB7)
val LightOnSecondary = Color(0xFFFFFFFF)
val LightSecondaryContainer = Color(0xFFD6E3FF)
val LightOnSecondaryContainer = Color(0xFF001B3D)

val LightTertiary = Color(0xFF00696C)
val LightOnTertiary = Color(0xFFFFFFFF)
val LightTertiaryContainer = Color(0xFFCEF7F9)
val LightOnTertiaryContainer = Color(0xFF002021)

val LightBackground = Color(0xFFF8F8FC)
val LightOnBackground = Color(0xFF181822)
val LightSurface = Color(0xFFFFFFFF)
val LightOnSurface = Color(0xFF181822)

val LightSurfaceVariant = Color(0xFFE6E6F0)
val LightOnSurfaceVariant = Color(0xFF4A4A5A)

// White -> light panel ladder
val LightSurfaceContainerLowest = Color(0xFFFFFFFF)
val LightSurfaceContainerLow = Color(0xFFF8F8FC)
val LightSurfaceContainer = Color(0xFFF1F1F7)
val LightSurfaceContainerHigh = Color(0xFFE6E6F0)
val LightSurfaceContainerHighest = Color(0xFFDADAE6)

val LightOutline = Color(0xFF6E6E80)
val LightOutlineVariant = Color(0xFFD0D0DE)

val LightInverseSurface = Color(0xFF181822)
val LightInverseOnSurface = Color(0xFFF8F8FC)
val LightInversePrimary = Color(0xFFB8AEFF)

val LightError = Color(0xFFB02945)
val LightOnError = Color(0xFFFFFFFF)
val LightErrorContainer = Color(0xFFFFDADC)
val LightOnErrorContainer = Color(0xFF40000F)

// ---------------------------------------------------------------------------
// App-specific semantic extensions (§2.3 PaheSemanticColors)
// ---------------------------------------------------------------------------

/**
 * Semantic roles that are NOT Material 3 `ColorScheme` roles. Colour is never
 * the only signal (design system rule) — these always pair with an icon/text
 * label at the call site.
 *
 * @property success status-only lime (`Completed`, `Verified`, `Granted`,
 *   `Up to date`) — never an ordinary action colour.
 * @property warning caution notices (`Permission needed`, SAF fallbacks).
 * @property disabled unavailable/disabled content (unavailable audio options,
 *   non-selectable rows).
 */
data class PaheSemanticColors(
    val success: Color,
    val onSuccess: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val warning: Color,
    val onWarning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    val disabled: Color,
    val onDisabled: Color,
    val disabledContainer: Color,
    val onDisabledContainer: Color,
)

internal val DarkSemanticColors = PaheSemanticColors(
    success = Color(0xFFC6F36B),
    onSuccess = Color(0xFF09090F),
    successContainer = Color(0xFF162411),
    onSuccessContainer = Color(0xFFC6F36B),
    warning = Color(0xFFFBBF24),
    onWarning = Color(0xFF09090F),
    warningContainer = Color(0xFF2B2108),
    onWarningContainer = Color(0xFFFDE68A),
    disabled = Color(0xFF484854),
    onDisabled = Color(0xFF828294),
    disabledContainer = Color(0xFF09090F),
    onDisabledContainer = Color(0xFF828294),
)

internal val LightSemanticColors = PaheSemanticColors(
    success = Color(0xFF374E00),
    onSuccess = Color(0xFFFFFFFF),
    successContainer = Color(0xFFE4F7BA),
    onSuccessContainer = Color(0xFF141F00),
    warning = Color(0xFF92400E),
    onWarning = Color(0xFFFFFFFF),
    warningContainer = Color(0xFFFEF3C7),
    onWarningContainer = Color(0xFF451A03),
    disabled = Color(0xFF9E9EAE),
    onDisabled = Color(0xFF6E6E80),
    disabledContainer = Color(0xFFF1F1F7),
    onDisabledContainer = Color(0xFF6E6E80),
)
