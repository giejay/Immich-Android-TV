package nl.giejay.android.tv.immich.home

import arrow.core.Either
import nl.giejay.android.tv.immich.api.model.Album
import nl.giejay.android.tv.immich.api.model.Asset
import nl.giejay.android.tv.immich.api.model.Memory
import nl.giejay.android.tv.immich.api.model.Person

data class HomeSnapshot(
    val memories: List<Memory> = emptyList(),
    val albums: List<Album> = emptyList(),
    val people: List<Person> = emptyList(),
    val recentAssets: List<Asset> = emptyList(),
    val randomAssets: List<Asset> = emptyList(),
    val seasonalAssets: List<Asset> = emptyList(),
    val folderPaths: List<String> = emptyList(),
)

interface HomeRepository {
    suspend fun loadHomeSnapshot(): Either<String, HomeSnapshot>
}
