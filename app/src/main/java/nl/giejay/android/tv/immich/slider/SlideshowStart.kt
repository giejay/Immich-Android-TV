package nl.giejay.android.tv.immich.slider

/**
 * Whether the viewer starts playing by itself: for memories and the play buttons, but not for a
 * photo that was opened itself. When [isReturning] from another screen, such as the overlay editor,
 * it only continues what [wasPlaying] before.
 */
internal fun ImmichMediaSliderArgs.startsPlaying(isReturning: Boolean, wasPlaying: Boolean): Boolean =
    if (isReturning) wasPlaying else timelineView || autoPlay
