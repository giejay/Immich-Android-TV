package nl.giejay.android.tv.immich.album

import arrow.core.Either
import nl.giejay.android.tv.immich.api.ApiClient
import nl.giejay.android.tv.immich.api.model.Album
import nl.giejay.android.tv.immich.shared.prefs.AppPreferences
import javax.inject.Inject
import javax.inject.Provider
import javax.inject.Singleton

@Singleton
class ImmichAlbumRepository @Inject constructor(
    private val apiClientProvider: Provider<ApiClient>,
    private val preferences: AppPreferences,
) : AlbumRepository {

    override suspend fun loadAlbums(): Either<String, List<Album>> {
        if (!preferences.isLoggedIn()) {
            return Either.Left("Not signed in")
        }
        return apiClientProvider.get().listAlbums()
    }
}
