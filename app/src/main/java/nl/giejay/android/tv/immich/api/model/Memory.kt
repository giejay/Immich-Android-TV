package nl.giejay.android.tv.immich.api.model

import kotlinx.serialization.Serializable
import nl.giejay.android.tv.immich.api.serializer.DateSerializer
import java.util.Date

@Serializable
data class MemoryData(
    val year: Int,
)

/**
 * Mirror of Immich's MemoryResponseDto (GET /memories). `assets` reuses the same
 * AssetResponseDto shape already modeled by [Asset] elsewhere in the app.
 */
@Serializable
data class Memory(
    val id: String,
    val type: String,
    @Serializable(with = DateSerializer::class)
    val memoryAt: Date,
    val data: MemoryData,
    val assets: List<Asset> = emptyList(),
)
