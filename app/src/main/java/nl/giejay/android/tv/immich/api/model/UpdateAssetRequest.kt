package nl.giejay.android.tv.immich.api.model

import kotlinx.serialization.Serializable

@Serializable
data class UpdateAssetRequest(
    val isFavorite: Boolean,
)
