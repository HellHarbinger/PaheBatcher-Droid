package com.pahebatcher.app.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Stitch OLED tonal tokens (design-system palette).
 *
 * These are the exact hex values from the finalized Stitch mockups'
 * tailwind configuration (the canonical palette shared by every mockup and
 * `pahebatcher_design_system.md`). They are the approved accent ramps —
 * Material 3 tonal ramps are references only and must never expand the
 * palette (AGENTS §6 / task §6).
 *
 * The base roles (surface-1..4, divider, text-primary/secondary, primary,
 * secondary, tertiary/info, error, success and their containers) already live
 * in [androidx.compose.material3.MaterialTheme.colorScheme] /
 * [PaheSemanticColors]; this object adds only the tonal STEPS the mockups
 * use for selected states, tinted containers, hairline borders and
 * on-tint text (e.g. `bg-primary-20 text-primary-90 border-primary-40`).
 *
 * UI-only: nothing outside the presentation layer references these values.
 *
 * OWNERSHIP (audit L-8): this file owns the tonal STEPS; the Material 3
 * ColorScheme roles live in [Color.kt]. Some hex values are intentionally
 * equal on both sides (see the ownership note in [Color.kt]); the equality is
 * pinned by `StitchPaletteDriftTest`. Neither palette may be edited without
 * updating that test consciously.
 */
object StitchTonal {
    // ---- primary (violet #A78BFA ramp) ----
    val Primary10 = Color(0xFF21005E)
    val Primary20 = Color(0xFF381385)
    val Primary30 = Color(0xFF4F319C)
    val Primary40 = Color(0xFF674BB5)
    val Primary50 = Color(0xFF8065D0)
    val Primary60 = Color(0xFF9B7FED)
    val Primary70 = Color(0xFFB59CFF)
    val Primary80 = Color(0xFFCEBDFF)
    val Primary90 = Color(0xFFE8DDFF)

    // ---- secondary (electric blue #579BFF ramp) ----
    val Secondary10 = Color(0xFF001B3D)
    val Secondary20 = Color(0xFF003063)
    val Secondary30 = Color(0xFF00468C)
    val Secondary40 = Color(0xFF005DB7)
    val Secondary50 = Color(0xFF2876D8)
    val Secondary60 = Color(0xFF4B91F4)
    val Secondary70 = Color(0xFF79ACFF)
    val Secondary80 = Color(0xFFA9C7FF)
    val Secondary90 = Color(0xFFD6E3FF)

    // ---- tertiary (cyan #4DE4E8 ramp; the mockups' `info`) ----
    val Tertiary10 = Color(0xFF002021)
    val Tertiary20 = Color(0xFF003738)
    val Tertiary30 = Color(0xFF004F51)
    val Tertiary40 = Color(0xFF00696C)
    val Tertiary50 = Color(0xFF008587)
    val Tertiary60 = Color(0xFF00A1A4)
    val Tertiary70 = Color(0xFF00BEC2)
    val Tertiary80 = Color(0xFF3FDADE)
    val Tertiary90 = Color(0xFF65F7FB)

    // ---- error (coral #FF647C ramp) ----
    val Error10 = Color(0xFF40000F)
    val Error20 = Color(0xFF67001E)
    val Error30 = Color(0xFF8F092F)
    val Error40 = Color(0xFFB02945)
    val Error50 = Color(0xFFD2425C)
    val Error60 = Color(0xFFF45C74)
    val Error70 = Color(0xFFFF8795)
    val Error80 = Color(0xFFFFB2B9)
    val Error90 = Color(0xFFFFDADC)

    // ---- success (lime #C6F36B ramp) ----
    val Success10 = Color(0xFF141F00)
    val Success20 = Color(0xFF253600)
    val Success30 = Color(0xFF374E00)
    val Success40 = Color(0xFF4A6700)
    val Success50 = Color(0xFF5E8200)
    val Success60 = Color(0xFF769D1C)
    val Success70 = Color(0xFF8FB938)
    val Success80 = Color(0xFFAAD551)
    val Success90 = Color(0xFFC5F26A)

    /** `text-tertiary` — muted labels, disabled glyphs (== outline). */
    val TextTertiary = Color(0xFF828294)

    /** `text-disabled` — dimmed/disabled rows. */
    val TextDisabled = Color(0xFF484854)
}
