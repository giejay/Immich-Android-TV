package nl.giejay.android.tv.immich.slider

import arrow.core.Either
import nl.giejay.android.tv.immich.api.model.Album
import nl.giejay.android.tv.immich.api.model.Asset

data class PhotoDetailsRaw(
    val asset: Asset,
    val albums: List<Album>,
)

interface PhotoDetailsRepository {
    suspend fun loadDetails(assetId: String): Either<String, PhotoDetailsRaw>
}
