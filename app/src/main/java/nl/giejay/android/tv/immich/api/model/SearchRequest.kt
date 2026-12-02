package nl.giejay.android.tv.immich.api.model

import kotlinx.serialization.Serializable
import nl.giejay.android.tv.immich.api.serializer.UuidSerializer
import java.util.UUID

@Serializable
data class SearchRequest(
    val page: Int? = 0,
    val size: Int = 100,
    val albumIds: List<String> = emptyList(),
    val order: String? = "desc",
    val type: String? = null,
    val personIds: List<@Serializable(with = UuidSerializer::class) UUID> = emptyList(),
    val takenBefore: String? = null,
    val takenAfter: String? = null,
    val withExif: Boolean = true,
    val visibility: String? = null,
    val isFavorite: Boolean = false,
)
