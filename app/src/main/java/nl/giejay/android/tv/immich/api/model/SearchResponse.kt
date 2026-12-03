package nl.giejay.android.tv.immich.api.model

import kotlinx.serialization.Serializable

@Serializable
data class SearchResponse(
    val albums: SearchAlbumResponseDto = SearchAlbumResponseDto(),
    val assets: SearchAssetResponseDto,
)

@Serializable
data class SearchAlbumResponseDto(
    val total: Int = 0,
    val count: Int = 0,
    val items: List<Album> = emptyList(),
)

@Serializable
data class SearchAssetResponseDto(
    val total: Int? = null,
    val count: Int = 0,
    val items: List<Asset> = emptyList(),
    val nextPage: String? = null,
)
