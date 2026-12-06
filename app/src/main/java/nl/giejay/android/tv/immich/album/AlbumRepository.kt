package nl.giejay.android.tv.immich.album

import arrow.core.Either
import nl.giejay.android.tv.immich.api.model.Album

interface AlbumRepository {
    suspend fun loadAlbums(): Either<String, List<Album>>
}
