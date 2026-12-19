package nl.giejay.android.tv.immich.api.model

import kotlinx.serialization.Serializable

/** One geotagged asset from `GET /map/markers`; place names are null until Immich reverse-geocodes it. */
@Serializable
data class MapMarker(
    val id: String,
    val city: String? = null,
    val state: String? = null,
    val country: String? = null,
)
