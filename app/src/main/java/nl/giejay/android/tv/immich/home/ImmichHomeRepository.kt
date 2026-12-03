package nl.giejay.android.tv.immich.home

import arrow.core.Either
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import nl.giejay.android.tv.immich.api.ApiClient
import nl.giejay.android.tv.immich.api.model.Folder
import nl.giejay.android.tv.immich.shared.prefs.AppPreferences
import nl.giejay.android.tv.immich.shared.prefs.ContentType
import javax.inject.Inject
import javax.inject.Provider
import javax.inject.Singleton

private const val RECENT_HOME_LIMIT = 20
private const val FOLDER_PREVIEW_LIMIT = 3

@Singleton
class ImmichHomeRepository @Inject constructor(
    private val apiClientProvider: Provider<ApiClient>,
    private val preferences: AppPreferences,
) : HomeRepository {

    override suspend fun loadHomeSnapshot(): Either<String, HomeSnapshot> {
        if (!preferences.isLoggedIn()) {
            return Either.Left("Not signed in")
        }
        val client = apiClientProvider.get()
        return coroutineScope {
            val memoriesDeferred = async { client.getMemories() }
            val albumsDeferred = async { client.listAlbums() }
            val peopleDeferred = async { client.listPeople() }
            val recentDeferred = async {
                client.recentAssets(page = 1, pageCount = RECENT_HOME_LIMIT, contentType = ContentType.ALL)
            }
            val randomDeferred = async {
                client.listAssets(page = 1, pageCount = 1, random = true, contentType = ContentType.IMAGE)
            }
            val seasonalDeferred = async {
                client.similarAssets(page = 1, pageCount = 1, contentType = ContentType.IMAGE)
            }
            val foldersDeferred = async { client.listFolders() }

            val memories = memoriesDeferred.await()
            val albums = albumsDeferred.await()
            val people = peopleDeferred.await()
            val recent = recentDeferred.await()
            val random = randomDeferred.await()
            val seasonal = seasonalDeferred.await()
            val folders = foldersDeferred.await()

            val results = listOf(memories, albums, people, recent)
            val firstError = results.firstNotNullOfOrNull { it.leftOrNull() }
            if (results.all { it.isLeft() } && firstError != null) {
                Either.Left(firstError)
            } else {
                Either.Right(
                    HomeSnapshot(
                        memories = memories.getOrNull().orEmpty(),
                        albums = albums.getOrNull().orEmpty().sortedByDescending { it.updatedAt },
                        people = people.getOrNull().orEmpty(),
                        recentAssets = recent.getOrNull()?.assets.orEmpty(),
                        randomAssets = random.getOrNull()?.assets.orEmpty(),
                        seasonalAssets = seasonal.getOrNull()?.assets.orEmpty(),
                        folderPaths = folders.getOrNull()?.let { collectTopFolderPaths(it) }.orEmpty(),
                    ),
                )
            }
        }
    }
}

private fun collectTopFolderPaths(root: Folder): List<String> {
    val paths = mutableListOf<String>()
    fun walk(node: Folder) {
        if (paths.size >= FOLDER_PREVIEW_LIMIT) return
        if (node.children.isEmpty()) {
            val full = node.getFullPath()
            if (full.isNotBlank() && full != "/") {
                paths += full
            }
        } else {
            node.children.forEach { walk(it) }
        }
    }
    walk(root)
    return paths
}
