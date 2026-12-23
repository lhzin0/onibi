package eu.kanade.tachiyomi.widget

import dev.icerock.moko.resources.StringResource
import yokai.i18n.MR

/**
 * How much of what's behind is seen through the glass of the floating surfaces.
 *
 * @param darkTint opacity of the tint of dark surfaces, enough to keep text readable over any cover.
 * @param lightTint the same for light surfaces, which need more of it: their secondary text has less
 * contrast to spare.
 * @param buttonTint the same for buttons, which only hold an icon.
 */
enum class GlassLevel(
    val prefValue: Int,
    val titleRes: StringResource,
    val darkTint: Int,
    val lightTint: Int,
    val buttonTint: Int,
) {
    OFF(0, MR.strings.glass_effect_off, 255, 255, 255),
    SUBTLE(1, MR.strings.glass_effect_subtle, 226, 240, 179),
    DEFAULT(2, MR.strings.default_value, 200, 226, 128),
    STRONG(3, MR.strings.glass_effect_strong, 184, 214, 89),
    ;

    companion object {
        fun fromPreference(value: Int) = entries.find { it.prefValue == value } ?: DEFAULT
    }
}
