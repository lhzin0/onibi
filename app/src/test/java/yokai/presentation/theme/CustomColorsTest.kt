package yokai.presentation.theme

import androidx.compose.ui.graphics.toArgb
import eu.kanade.tachiyomi.util.system.appIconOfHue
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import yokai.domain.base.BasePreferences.AppIcons
import kotlin.math.abs

class CustomColorsTest {

    /** The slider would jump otherwise */
    @Test
    fun `hue survives becoming a colour`() {
        (0..350 step 10).forEach { hue ->
            val difference = abs(hueOf(seedOfHue(hue.toFloat())) - hue) % 360
            assertTrue(minOf(difference, 360 - difference) < 3f, "hue $hue is off by $difference")
        }
    }

    @Test
    fun `text can be read over the accent for any colour`() {
        (0..350 step 10).forEach { hue ->
            listOf(true, false).forEach { isDark ->
                val scheme = customColorScheme(seedOfHue(hue.toFloat()), isDark)
                val contrast = contrast(luminance(scheme.primary.toArgb()), luminance(scheme.onPrimary.toArgb()))
                assertTrue(contrast >= 4.5, "hue $hue, dark $isDark: $contrast")
            }
        }
    }

    @Test
    fun `icon goes with the colour`() {
        assertEquals(AppIcons.DEFAULT, appIconOfHue(hueOf(0xFF2E9BFF.toInt())))
        assertEquals(AppIcons.TEAL, appIconOfHue(hueOf(0xFF3FD08C.toInt())))
        assertEquals(AppIcons.PINK, appIconOfHue(hueOf(0xFFF26A97.toInt())))
        assertEquals(AppIcons.RED, appIconOfHue(hueOf(0xFFFF5522.toInt())))
    }

    private fun contrast(a: Double, b: Double) = (maxOf(a, b) + 0.05) / (minOf(a, b) + 0.05)

    private fun luminance(color: Int): Double {
        fun channel(shift: Int): Double {
            val value = (color shr shift and 0xFF) / 255.0
            return if (value <= 0.04045) value / 12.92 else Math.pow((value + 0.055) / 1.055, 2.4)
        }
        return 0.2126 * channel(16) + 0.7152 * channel(8) + 0.0722 * channel(0)
    }
}
