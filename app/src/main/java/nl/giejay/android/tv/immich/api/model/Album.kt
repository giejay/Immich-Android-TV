package nl.giejay.android.tv.immich.api.model

import kotlinx.serialization.Serializable
import nl.giejay.android.tv.immich.api.serializer.DateSerializer
import java.util.Date

@Serializable
data class AlbumOwner(
    val id: String = "",
    val name: String = "",
)

@Serializable
data class Album(
    val albumName: String,
    val description: String = "",
    val id: String,
    val albumThumbnailAssetId: String? = null,
    @Serializable(with = DateSerializer::class)
    val updatedAt: Date,
    @Serializable(with = DateSerializer::class)
    val startDate: Date? = null,
    @Serializable(with = DateSerializer::class)
    val endDate: Date? = null,
    val assetCount: Int = 0,
    val shared: Boolean = false,
    val owner: AlbumOwner? = null,
)
