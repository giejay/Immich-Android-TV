package nl.giejay.android.tv.immich.search

import arrow.core.Either
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import nl.giejay.android.tv.immich.api.ApiClient
import nl.giejay.android.tv.immich.api.model.Person
import nl.giejay.android.tv.immich.api.model.PhotoSearchRequest
import nl.giejay.android.tv.immich.api.model.SearchAssetResponseDto
import javax.inject.Inject
import javax.inject.Provider

interface PhotoSearchRepository {
    suspend fun findPhotos(request: PhotoSearchRequest): Either<String, SearchAssetResponseDto>
    suspend fun listPeople(): Either<String, List<Person>>
    suspend fun listSuggestions(
        type: String,
        country: String? = null,
        state: String? = null,
    ): Either<String, List<String>>
}

class ImmichPhotoSearchRepository @Inject constructor(
    private val client: Provider<ApiClient>,
) : PhotoSearchRepository {
    override suspend fun findPhotos(request: PhotoSearchRequest): Either<String, SearchAssetResponseDto> =
        client.get().searchPhotos(request).map { it.assets }

    override suspend fun listPeople(): Either<String, List<Person>> = client.get().listPeople()

    override suspend fun listSuggestions(type: String, country: String?, state: String?): Either<String, List<String>> =
        client.get().searchSuggestions(type, country, state)
}

@Module
@InstallIn(SingletonComponent::class)
abstract class PhotoSearchModule {
    @Binds
    abstract fun bindPhotoSearchRepository(implementation: ImmichPhotoSearchRepository): PhotoSearchRepository
}
