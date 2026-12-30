package nl.giejay.mediaslider.overlay

import androidx.annotation.ColorInt
import kotlinx.serialization.Serializable

/** Text colours a field can have. They are light, because the overlay is drawn over photos. */
@Serializable
@Suppress("MagicNumber")
enum class OverlayTextColor(@ColorInt private val argb: Int?) {
    /** The text colour of the theme. */
    DEFAULT(null),
    PALE_YELLOW(0xFFFFF0A6.toInt()),
    AMBER(0xFFFFC46B.toInt()),
    CORAL(0xFFFF9F8A.toInt()),
    PINK(0xFFF7A8C4.toInt()),
    LILAC(0xFFCDB4F6.toInt()),
    SKY(0xFF9CD3FF.toInt()),
    MINT(0xFFA5E8C4.toInt()),
    ;

    @ColorInt
    fun resolve(@ColorInt themeColor: Int): Int = argb ?: themeColor
}
