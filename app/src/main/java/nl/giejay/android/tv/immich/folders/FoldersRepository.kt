package nl.giejay.android.tv.immich.folders

import arrow.core.Either
import nl.giejay.android.tv.immich.api.model.Asset

interface FoldersRepository {
    /** The folder paths exactly as `GET /view/folder/unique-paths` returned them. */
    suspend fun loadFolderPaths(): Either<String, List<String>>

    /** Assets of one folder; [fullPath] must be the server's own string (see [FolderNode]). */
    suspend fun loadAssets(fullPath: String): Either<String, List<Asset>>
}
