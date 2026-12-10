package nl.giejay.mediaslider.config

/**
 * How the next asset enters the slider.
 *
 * [SLIDE] slides the pager sideways, [FADE] dips the current page out and the next one in through
 * the background, and [CUT] swaps pages instantly. Motion effects such as Ken Burns are separate
 * (see `zoomEffectPercent`), so [CUT] plus a zoom effect reads as Ken Burns.
 */
enum class SliderTransition {
    SLIDE,
    FADE,
    CUT,
}
