package nl.giejay.android.tv.immich.search

import androidx.annotation.StringRes
import nl.giejay.android.tv.immich.R

internal enum class PlaceField(@StringRes val titleRes: Int) {
    COUNTRY(R.string.search_country),
    REGION(R.string.search_region),
    CITY(R.string.search_city),
}
