package nl.giejay.android.tv.immich.shared.prefs

import androidx.annotation.StringRes
import nl.giejay.android.tv.immich.R

/** How the photo grids shape their tiles. */
enum class PhotoLayout(@StringRes override val titleRes: Int) : EnumWithTitle {
    /** Every photo keeps its own proportions, like in the timeline. */
    ORIGINAL(R.string.photo_layout_original),

    /** Every photo is cropped to a square. */
    SQUARE(R.string.photo_layout_square),
    ;

    companion object {
        fun valueOfSafe(name: String, default: PhotoLayout): PhotoLayout = entries.find { it.name == name } ?: default
    }
}
