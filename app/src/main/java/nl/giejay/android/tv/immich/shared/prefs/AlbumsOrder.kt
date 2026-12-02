package nl.giejay.android.tv.immich.shared.prefs

import androidx.annotation.StringRes
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.api.model.Album

enum class AlbumsOrder(
    @StringRes override val titleRes: Int,
    val sort: Comparator<Album>,
) : EnumWithTitle {
    ALPHABETICALLY_A_Z(R.string.order_alphabetically_az, compareBy { it.albumName }),
    ALPHABETICALLY_Z_A(R.string.order_alphabetically_za, ALPHABETICALLY_A_Z.sort.reversed()),
    LAST_UPDATED(R.string.order_last_updated, compareByDescending { it.endDate }),
    LEAST_UPDATED(R.string.order_least_updated, LAST_UPDATED.sort.reversed()),
    ASSET_COUNT(R.string.albums_order_asset_count, compareBy<Album> { it.assetCount }.reversed()),
    ;

    companion object {
        fun valueOfSafe(name: String, default: AlbumsOrder): AlbumsOrder =
            entries.find { it.toString() == name } ?: default
    }
}
