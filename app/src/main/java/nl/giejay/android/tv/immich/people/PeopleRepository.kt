package nl.giejay.android.tv.immich.people

import arrow.core.Either
import nl.giejay.android.tv.immich.api.model.Asset
import nl.giejay.android.tv.immich.api.model.Person
import nl.giejay.android.tv.immich.shared.prefs.ContentType
import nl.giejay.android.tv.immich.shared.prefs.PhotosOrder
import java.util.UUID

data class PeoplePage(
    val people: List<Person>,
    val hiddenCount: Int,
    /** Person id → number of assets they appear in. Empty when the server cannot report it. */
    val photoCounts: Map<UUID, Int> = emptyMap(),
)

data class PersonAssetPage(
    val assets: List<Asset>,
    val hasMore: Boolean,
)

interface PeopleRepository {
    suspend fun loadPeople(withHidden: Boolean = false): Either<String, PeoplePage>

    suspend fun loadPersonAssets(
        personId: UUID,
        page: Int,
        pageCount: Int,
        order: PhotosOrder,
        contentType: ContentType,
        favoritesOnly: Boolean,
    ): Either<String, PersonAssetPage>
}
