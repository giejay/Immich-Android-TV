package nl.giejay.android.tv.immich.folders

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import arrow.core.Either
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import nl.giejay.android.tv.immich.api.model.Asset
import nl.giejay.android.tv.immich.api.util.ApiUtil
import nl.giejay.android.tv.immich.shared.prefs.AppPreferences
import nl.giejay.android.tv.immich.shared.prefs.SLIDER_LOAD_EDITED_PHOTO
import javax.inject.Inject

private const val STOP_TIMEOUT_MS = 5_000L
private const val PREVIEW_DEBOUNCE_MS = 150L
private const val THUMBNAIL_FORMAT = "thumbnail"
private const val SUBTREE_CONCURRENCY = 6
private const val PREVIEW_MAX_ASSETS = 200

private data class FoldersNavState(
    val tree: FolderNode? = null,
    val currentPath: String = "",
    val includeSubfolders: Boolean = false,
    val focusedPath: String? = null,
    val focusRequest: FolderFocusRequest? = null,
    val isLoadingTree: Boolean = true,
    val errorMessage: String? = null,
)

/** The slider can page past the preview; such an asset has no tile, so its folder gets focus. */
private fun FoldersNavState.withFocusOn(assetId: String, previewAssets: List<Asset>): FoldersNavState {
    val target = when {
        previewAssets.any { it.id == assetId } -> FolderFocusTarget.Asset(assetId)
        focusedPath != null -> FolderFocusTarget.Row(focusedPath)
        else -> FolderFocusTarget.Up
    }
    return copy(focusRequest = FolderFocusRequest(target))
}

private data class FolderPreviewState(
    val folderPath: String = "",
    val assets: List<Asset> = emptyList(),
    val remainingSubtreePaths: List<String> = emptyList(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
)

private data class SubtreeBatch(
    val assets: List<Asset>,
    val remainingPaths: List<String>,
)

private data class PreviewTarget(
    val currentPath: String,
    val focusedPath: String?,
    val includeSubfolders: Boolean,
) {
    val folderPath: String get() = focusedPath ?: currentPath
}

@HiltViewModel
class FoldersViewModel @Inject constructor(
    private val repository: FoldersRepository,
    private val preferences: AppPreferences,
) : ViewModel() {

    private val navState = MutableStateFlow(FoldersNavState())
    private val previewState = MutableStateFlow(FolderPreviewState())

    /** Per-session asset cache: stepping through folders must not refetch a folder already seen. */
    private val assetCache = mutableMapOf<String, List<Asset>>()

    /** Row counts and covers; also warmed by every preview, so rows fill in as folders are shown. */
    private val summaries = FolderSummaryStore(viewModelScope) { loadFolder(it) }

    /** Guards against a slow folder landing after the user already previews another one. */
    private var previewGeneration = 0
    private var pendingOpenPath: String? = null

    val uiState: StateFlow<FoldersUiState> = combine(
        navState,
        previewState,
        summaries.state,
        preferences.observe(SLIDER_LOAD_EDITED_PHOTO),
    ) { nav, preview, summaries, loadEdited ->
        buildUiState(nav, preview, summaries, loadEdited, preferences.hostName)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = FoldersUiState(),
    )

    init {
        refreshTree()
        viewModelScope.launch {
            navState
                .map { PreviewTarget(it.currentPath, it.focusedPath, it.includeSubfolders) }
                .distinctUntilChanged()
                .collectLatest { target ->
                    // collectLatest cancels the delay when focus moves again, which debounces the
                    // preview without an opt-in FlowPreview operator.
                    delay(PREVIEW_DEBOUNCE_MS)
                    loadPreview(target)
                }
        }
        viewModelScope.launch {
            // One level of rows is summarised at a time; moving to another level cancels it.
            navState
                .map { it.subfolderPaths() }
                .distinctUntilChanged()
                .collect { paths -> summaries.loadLevel(paths) }
        }
    }

    fun onAction(action: FoldersAction) {
        when (action) {
            is FoldersAction.OpenFolder ->
                openFolder(action.fullPath, navState.value.tree?.find(action.fullPath).firstRow())
            is FoldersAction.FocusFolder -> navState.value = navState.value.copy(focusedPath = action.fullPath)
            FoldersAction.StepUp -> stepUp()
            is FoldersAction.NavigateTo -> navigateTo(action.fullPath)
            FoldersAction.ToggleIncludeSubfolders ->
                navState.value = navState.value.copy(includeSubfolders = !navState.value.includeSubfolders)
            is FoldersAction.RestoreFocusTo ->
                navState.value = navState.value.withFocusOn(action.assetId, previewState.value.assets)
            FoldersAction.ConsumeFocusRequest -> navState.value = navState.value.copy(focusRequest = null)
            FoldersAction.Refresh -> refreshTree()
        }
    }

    /** The assets of the current preview, in slider order; [FoldersUiState.canPlay] gates the button. */
    fun assetsForSlider(): List<Asset> = previewState.value.assets

    /**
     * Streams remaining descendant folders when a subtree preview stopped at [PREVIEW_MAX_ASSETS].
     * Returns `null` when the entire subtree (or single folder) is already in memory.
     */
    fun sliderLoadMore(): (suspend () -> Pair<List<Asset>, Boolean>)? {
        val snapshot = previewState.value
        if (snapshot.remainingSubtreePaths.isEmpty()) return null
        val queue = ArrayDeque(snapshot.remainingSubtreePaths)
        val seenIds = snapshot.assets.mapTo(mutableSetOf()) { it.id }
        return suspend { loadNextSubtreeChunk(queue, seenIds, ::loadFolder) }
    }

    fun openPathWhenReady(rawPath: String) {
        val tree = navState.value.tree
        if (tree == null) {
            pendingOpenPath = rawPath
            return
        }
        // Focus on a subfolder would replace the preview of the folder that was asked for.
        resolveClosestFolderPath(tree, rawPath)?.let { openFolder(it, FolderFocusTarget.Up) }
    }

    private fun openFolder(fullPath: String, focusTarget: FolderFocusTarget) {
        navState.value = navState.value.copy(
            currentPath = fullPath,
            focusedPath = null,
            focusRequest = FolderFocusRequest(focusTarget),
        )
    }

    private fun stepUp() {
        val state = navState.value
        if (state.currentPath.isEmpty()) return
        val child = state.currentPath
        navState.value = state.copy(
            currentPath = parentPathOf(child),
            focusedPath = null,
            // Stepping up lands on the row of the folder that was just left.
            focusRequest = FolderFocusRequest(FolderFocusTarget.Row(child)),
        )
    }

    private fun navigateTo(fullPath: String) {
        if (fullPath == navState.value.currentPath) return
        navState.value = navState.value.copy(currentPath = fullPath, focusedPath = null, focusRequest = null)
    }

    private fun refreshTree() {
        navState.value = navState.value.copy(isLoadingTree = true, errorMessage = null)
        viewModelScope.launch {
            repository.loadFolderPaths().fold(
                ifLeft = { error ->
                    navState.value = navState.value.copy(isLoadingTree = false, errorMessage = error)
                },
                ifRight = ::onTreeLoaded,
            )
        }
    }

    private fun onTreeLoaded(paths: List<String>) {
        val tree = buildFolderTree(paths)
        val state = navState.value
        val requested = pendingOpenPath?.also { pendingOpenPath = null }?.let { resolveClosestFolderPath(tree, it) }
        // Keep the open folder across a refresh, but never point at a folder that disappeared.
        val currentPath = requested
            ?: state.currentPath.takeIf { it.isEmpty() || tree.find(it) != null }.orEmpty()
        navState.value = state.copy(
            tree = tree,
            currentPath = currentPath,
            focusedPath = null,
            focusRequest = if (requested != null) FolderFocusRequest(FolderFocusTarget.Up) else state.focusRequest,
            isLoadingTree = false,
            errorMessage = null,
        )
    }

    private suspend fun loadPreview(target: PreviewTarget) {
        val generation = ++previewGeneration
        val path = target.folderPath
        if (path.isEmpty()) {
            previewState.value = FolderPreviewState()
            return
        }
        previewState.value = FolderPreviewState(folderPath = path, isLoading = true)
        val node = navState.value.tree?.find(path)
        val result = if (target.includeSubfolders && node != null) {
            loadSubtree(node, ::loadFolder)
        } else {
            loadFolder(path).map { SubtreeBatch(assets = it, remainingPaths = emptyList()) }
        }
        if (generation != previewGeneration) return
        previewState.value = result.fold(
            ifLeft = { error -> FolderPreviewState(folderPath = path, errorMessage = error) },
            ifRight = { batch ->
                FolderPreviewState(
                    folderPath = path,
                    assets = batch.assets,
                    remainingSubtreePaths = batch.remainingPaths,
                )
            },
        )
    }

    private suspend fun loadFolder(path: String): Either<String, List<Asset>> {
        assetCache[path]?.let { return Either.Right(it) }
        return repository.loadAssets(path).map { assets ->
            assetCache[path] = assets
            summaries.record(path, assets)
            assets
        }
    }
}

/**
 * Assets of [node] plus descendant folders up to [PREVIEW_MAX_ASSETS]. Any unloaded
 * descendants are returned in [SubtreeBatch.remainingPaths] so [FoldersViewModel.sliderLoadMore]
 * can stream them during slideshow playback.
 */
private suspend fun loadSubtree(
    node: FolderNode,
    loadFolder: suspend (String) -> Either<String, List<Asset>>,
): Either<String, SubtreeBatch> {
    val own = loadFolder(node.fullPath)
    val error = own.leftOrNull()
    if (error != null) return Either.Left(error)
    val assets = own.getOrNull().orEmpty().toMutableList()
    val descendants = node.descendantPaths()
    var nextIndex = 0
    if (descendants.isNotEmpty() && assets.size < PREVIEW_MAX_ASSETS) {
        coroutineScope {
            for (chunk in descendants.chunked(SUBTREE_CONCURRENCY)) {
                if (assets.size >= PREVIEW_MAX_ASSETS) break
                val chunkResults = chunk.map { path -> async { loadFolder(path).getOrNull().orEmpty() } }.awaitAll()
                chunkResults.forEach { assets += it }
                nextIndex += chunk.size
            }
        }
    }
    val remaining = if (nextIndex < descendants.size) {
        descendants.subList(nextIndex, descendants.size)
    } else {
        emptyList()
    }
    return Either.Right(SubtreeBatch(assets = assets.distinctBy { it.id }, remainingPaths = remaining))
}

private suspend fun loadNextSubtreeChunk(
    queue: ArrayDeque<String>,
    seenIds: MutableSet<String>,
    loadFolder: suspend (String) -> Either<String, List<Asset>>,
): Pair<List<Asset>, Boolean> {
    val newAssets = mutableListOf<Asset>()
    coroutineScope {
        while (queue.isNotEmpty() && newAssets.size < PREVIEW_MAX_ASSETS) {
            val batchCount = minOf(SUBTREE_CONCURRENCY, queue.size)
            val chunk = List(batchCount) { queue.removeFirst() }
            val chunkResults = chunk.map { path -> async { loadFolder(path).getOrNull().orEmpty() } }.awaitAll()
            chunkResults.flatten().forEach { asset ->
                if (seenIds.add(asset.id)) newAssets += asset
            }
        }
    }
    return newAssets to queue.isNotEmpty()
}

private fun parentPathOf(path: String): String {
    val index = path.lastIndexOf('/')
    return if (index <= 0) "" else path.substring(0, index)
}

private fun resolveClosestFolderPath(tree: FolderNode, rawPath: String): String? {
    val normalized = rawPath.trim().trim('/')
    if (normalized.isEmpty()) return null
    val allPaths = collectFolderPaths(tree)
    val exact = allPaths.firstOrNull { it.trim('/') == normalized }
    val suffixMatch = allPaths
        .filter { candidate ->
            val trimmed = candidate.trim('/')
            normalized == trimmed || normalized.endsWith("/$trimmed") || trimmed.endsWith("/$normalized")
        }
        .maxByOrNull { it.length }
    var probe = normalized
    var ancestor: String? = null
    while (probe.isNotEmpty() && ancestor == null) {
        ancestor = allPaths.firstOrNull { it.trim('/') == probe }
        probe = parentPathOf(probe)
    }
    return exact ?: suffixMatch ?: ancestor
}

private fun collectFolderPaths(node: FolderNode): List<String> = buildList {
    if (node.fullPath.isNotEmpty()) add(node.fullPath)
    node.children.forEach { addAll(collectFolderPaths(it)) }
}

private fun breadcrumbsFor(tree: FolderNode?, currentPath: String): List<FoldersBreadcrumb> {
    if (tree == null || currentPath.isEmpty()) return emptyList()
    val crumbs = mutableListOf<FoldersBreadcrumb>()
    var path = currentPath
    while (path.isNotEmpty()) {
        val node = tree.find(path) ?: break
        crumbs += FoldersBreadcrumb(node.name, node.fullPath)
        path = parentPathOf(path)
    }
    return crumbs.asReversed()
}

private fun buildUiState(
    nav: FoldersNavState,
    preview: FolderPreviewState,
    summaries: Map<String, FolderSummary>,
    loadEdited: Boolean,
    hostName: String,
): FoldersUiState {
    val tree = nav.tree
    val node = tree?.find(nav.currentPath)
    val parent = nav.currentPath.takeIf { it.isNotEmpty() }?.let { tree?.find(parentPathOf(it)) }
    return FoldersUiState(
        breadcrumbs = breadcrumbsFor(tree, nav.currentPath),
        currentPath = nav.currentPath,
        parentName = parent?.name.orEmpty(),
        subfolders = node?.children
            ?.map { child ->
                child.toRow(
                    summaries = summaries,
                    includeSubfolders = nav.includeSubfolders,
                    hostName = hostName,
                    loadEdited = loadEdited,
                )
            }
            .orEmpty(),
        focusedFolderPath = nav.focusedPath,
        previewFolderName = when {
            preview.folderPath.isEmpty() -> ""
            nav.focusedPath != null -> tree?.find(nav.focusedPath)?.name.orEmpty()
            else -> node?.name.orEmpty()
        },
        previewAssets = preview.assets.map { it.toPreviewAsset(hostName, loadEdited) },
        includeSubfolders = nav.includeSubfolders,
        canPlay = preview.assets.isNotEmpty(),
        focusRequest = nav.focusRequest,
        isLoadingTree = nav.isLoadingTree,
        isLoadingPreview = preview.isLoading,
        errorMessage = nav.errorMessage,
        previewErrorMessage = preview.errorMessage,
    )
}

private fun FolderNode.toRow(
    summaries: Map<String, FolderSummary>,
    includeSubfolders: Boolean,
    hostName: String,
    loadEdited: Boolean,
): FolderRow {
    val subfolderCount = children.size
    val summaryData = if (includeSubfolders) {
        val paths = listOf(fullPath) + descendantPaths()
        val summariesList = paths.mapNotNull { summaries[it] }
        val hasAny = summariesList.isNotEmpty()
        val photosSum = summariesList.sumOf { it.photoCount }
        val videosSum = summariesList.sumOf { it.videoCount }
        val coverAsset = summariesList.firstNotNullOfOrNull { it.coverAssetId }
        SummaryData(photosSum, videosSum, coverAsset, hasAny)
    } else {
        val summary = summaries[fullPath]
        SummaryData(
            photoCount = summary?.photoCount ?: 0,
            videoCount = summary?.videoCount ?: 0,
            coverAssetId = summary?.coverAssetId,
            hasCounts = summary != null,
        )
    }

    return FolderRow(
        name = name,
        fullPath = fullPath,
        photoCount = summaryData.photoCount,
        videoCount = summaryData.videoCount,
        subfolderCount = subfolderCount,
        hasCounts = summaryData.hasCounts,
        thumbnailUrl = summaryData.coverAssetId?.let { assetId ->
            ApiUtil.getThumbnailUrl(
                hostName = hostName,
                assetId = assetId,
                format = THUMBNAIL_FORMAT,
                loadEdited = loadEdited,
            )
        },
    )
}

private data class SummaryData(
    val photoCount: Int,
    val videoCount: Int,
    val coverAssetId: String?,
    val hasCounts: Boolean,
)

private fun FoldersNavState.subfolderPaths(): List<String> =
    tree?.find(currentPath)?.children?.map { it.fullPath }.orEmpty()

private fun Asset.toPreviewAsset(hostName: String, loadEdited: Boolean) = FolderPreviewAsset(
    id = id,
    thumbnailUrl = ApiUtil.getThumbnailUrl(
        hostName = hostName,
        assetId = id,
        format = THUMBNAIL_FORMAT,
        loadEdited = loadEdited,
    ),
    isVideo = isVideoAsset(),
    contentDescription = originalFileName ?: deviceAssetId.orEmpty(),
)
