package nl.giejay.android.tv.immich.shared.prefs

import androidx.annotation.StringRes
import kotlinx.serialization.Serializable
import nl.giejay.android.tv.immich.R

/**
 * Page transition preset shown on the Slideshow settings pane.
 *
 * The preset reuses the two knobs that already drive transitions — `SCREENSAVER_ANIMATE_ASSET_SLIDE`
 * (slide on/off) and `SLIDER_ZOOM_EFFECT` (Ken Burns zoom) — instead of adding a third stored value,
 * so existing installs and the Effects sub-screen stay consistent with the preset.
 */
@Serializable
enum class SlideshowTransition(@StringRes override val titleRes: Int) : EnumWithTitle {
    FADE(R.string.transition_fade),
    SLIDE(R.string.transition_slide),
    KEN_BURNS(R.string.transition_ken_burns),
    ;

    companion object {
        /** Zoom amount the Ken Burns preset selects; matches the zoom effect's default. */
        const val KEN_BURNS_ZOOM_PERCENT = 50

        /**
         * Slide wins over zoom: with the slide on the pager animates the change itself, and a zoom
         * effect on top of it reads as a glitch rather than as motion.
         */
        fun of(slideAnimation: Boolean, zoomPercent: Int): SlideshowTransition = when {
            slideAnimation -> SLIDE
            zoomPercent > 0 -> KEN_BURNS
            else -> FADE
        }
    }
}
