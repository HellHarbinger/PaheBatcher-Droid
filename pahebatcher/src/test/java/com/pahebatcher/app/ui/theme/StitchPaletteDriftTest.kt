package com.pahebatcher.app.ui.theme

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Audit L-8 — palette drift guard between [Color.kt] (Material 3
 * ColorScheme roles) and [StitchTonal] (the mockup's tonal steps).
 *
 * A handful of hex values are INTENTIONALLY identical across the two files:
 * independent tokens that trace to the same design reference (for example
 * `DarkOutline` and `StitchTonal.TextTertiary` are both the design system's
 * `text-tertiary` #828294). Neither palette may change without the other side
 * being considered, so every shared pair is pinned here. A failure means one
 * side drifted — decide consciously which value is right, then update this
 * list; never "fix" the test to make it pass.
 */
class StitchPaletteDriftTest {

    @Test
    fun overlappingColorAndStitchTonalValuesStayPinnedToTheDesignReference() {
        val sharedPairs = linkedMapOf(
            "DarkOutline == StitchTonal.TextTertiary" to
                (DarkOutline to StitchTonal.TextTertiary),
            "LightPrimary == StitchTonal.Primary40" to
                (LightPrimary to StitchTonal.Primary40),
            "LightPrimaryContainer == StitchTonal.Primary90" to
                (LightPrimaryContainer to StitchTonal.Primary90),
            "LightOnPrimaryContainer == StitchTonal.Primary10" to
                (LightOnPrimaryContainer to StitchTonal.Primary10),
            "LightSecondary == StitchTonal.Secondary40" to
                (LightSecondary to StitchTonal.Secondary40),
            "LightSecondaryContainer == StitchTonal.Secondary90" to
                (LightSecondaryContainer to StitchTonal.Secondary90),
            "LightOnSecondaryContainer == StitchTonal.Secondary10" to
                (LightOnSecondaryContainer to StitchTonal.Secondary10),
            "LightTertiary == StitchTonal.Tertiary40" to
                (LightTertiary to StitchTonal.Tertiary40),
            "LightOnTertiaryContainer == StitchTonal.Tertiary10" to
                (LightOnTertiaryContainer to StitchTonal.Tertiary10),
            "LightError == StitchTonal.Error40" to
                (LightError to StitchTonal.Error40),
            "LightErrorContainer == StitchTonal.Error90" to
                (LightErrorContainer to StitchTonal.Error90),
            "LightOnErrorContainer == StitchTonal.Error10" to
                (LightOnErrorContainer to StitchTonal.Error10),
        )

        sharedPairs.forEach { (name, pair) ->
            val (roleColor, tonalColor) = pair
            assertEquals(
                "$name drifted from its design-reference twin — update both " +
                    "sides consciously (and this test) or restore the shared " +
                    "value",
                roleColor,
                tonalColor,
            )
        }
    }
}
