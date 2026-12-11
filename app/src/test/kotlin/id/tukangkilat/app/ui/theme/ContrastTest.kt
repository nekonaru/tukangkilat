package id.tukangkilat.app.ui.theme

import androidx.compose.ui.graphics.Color
import kotlin.math.pow
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Guards the palette against invisible text: every foreground/background pairing the
 * screens use must meet WCAG AA (4.5:1 for text, 3:1 for icons and large glyphs) in
 * both light and dark themes. Fails loudly if a palette change breaks readability.
 */
class ContrastTest {

    private fun luminance(color: Color): Double {
        fun linear(channel: Float): Double =
            if (channel <= 0.04045) channel / 12.92 else ((channel + 0.055) / 1.055).pow(2.4)
        return 0.2126 * linear(color.red) + 0.7152 * linear(color.green) + 0.0722 * linear(color.blue)
    }

    private fun ratio(fg: Color, bg: Color): Double {
        val a = luminance(fg)
        val b = luminance(bg)
        val (hi, lo) = if (a >= b) a to b else b to a
        return (hi + 0.05) / (lo + 0.05)
    }

    private fun assertPair(name: String, fg: Color, bg: Color, min: Double) {
        val r = ratio(fg, bg)
        assertTrue(r >= min, "$name contrast $r below $min")
    }

    @Test
    fun `text pairings meet WCAG AA in light and dark`() {
        for ((mode, scheme, ext) in listOf(
            Triple("light", LightColors, LightTukangKilatColors),
            Triple("dark", DarkColors, DarkTukangKilatColors)
        )) {
            // Primary and secondary text on the surfaces screens actually use.
            assertPair("$mode onSurface/surface", scheme.onSurface, scheme.surface, 4.5)
            assertPair("$mode onSurface/surfaceContainer", scheme.onSurface, scheme.surfaceContainer, 4.5)
            assertPair("$mode onSurface/surfaceVariant", scheme.onSurface, scheme.surfaceVariant, 4.5)
            assertPair("$mode onSurfaceVariant/surface", scheme.onSurfaceVariant, scheme.surface, 4.5)
            assertPair("$mode onSurfaceVariant/surfaceContainer", scheme.onSurfaceVariant, scheme.surfaceContainer, 4.5)
            assertPair("$mode onSurfaceVariant/surfaceVariant", scheme.onSurfaceVariant, scheme.surfaceVariant, 4.5)
            // Text on colored containers.
            assertPair("$mode onPrimary/primary", scheme.onPrimary, scheme.primary, 4.5)
            assertPair("$mode onPrimaryContainer/primaryContainer", scheme.onPrimaryContainer, scheme.primaryContainer, 4.5)
            assertPair("$mode onError/error", scheme.onError, scheme.error, 4.5)
            assertPair("$mode error/surface", scheme.error, scheme.surface, 4.5)
            assertPair("$mode error/errorContainer", scheme.onErrorContainer, scheme.errorContainer, 4.5)
            assertPair("$mode success/successContainer", ext.success, ext.successContainer, 4.5)
            assertPair("$mode successContainer/success", ext.successContainer, ext.success, 4.5)
            assertPair("$mode warning/warningContainer", ext.warning, ext.warningContainer, 4.5)
            // Accent text (tertiary) on plain surfaces.
            assertPair("$mode tertiary/surface", scheme.tertiary, scheme.surface, 4.5)
            assertPair("$mode tertiary/surfaceContainer", scheme.tertiary, scheme.surfaceContainer, 4.5)
        }
    }

    @Test
    fun `icon pairings meet the 3 to 1 minimum in light and dark`() {
        for ((mode, scheme, ext) in listOf(
            Triple("light", LightColors, LightTukangKilatColors),
            Triple("dark", DarkColors, DarkTukangKilatColors)
        )) {
            assertPair("$mode tertiary/primaryContainer", scheme.tertiary, scheme.primaryContainer, 3.0)
            assertPair("$mode tertiary/surfaceContainer", scheme.tertiary, scheme.surfaceContainer, 3.0)
            assertPair("$mode onSurfaceVariant/surface", scheme.onSurfaceVariant, scheme.surface, 3.0)
            assertPair("$mode success/successContainer", ext.success, ext.successContainer, 3.0)
        }
    }
}
