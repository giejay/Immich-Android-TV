package nl.giejay.android.tv.immich.timeline

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import arrow.core.Either
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import nl.giejay.android.tv.immich.api.model.Asset
import nl.giejay.android.tv.immich.api.model.Memory
import nl.giejay.android.tv.immich.api.model.TimelineAsset
import nl.giejay.android.tv.immich.shared.prefs.API_KEY
import nl.giejay.android.tv.immich.shared.prefs.AppPreferences
import nl.giejay.android.tv.immich.shared.prefs.SHOW_PARTNER_PHOTOS_IN_TIMELINE
import nl.giejay.android.tv.immich.shared.prefs.SLIDER_FORCE_ORIGINAL_VIDEO
import nl.giejay.android.tv.immich.shared.prefs.SLIDER_LOAD_EDITED_PHOTO
import timber.log.Timber
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject

private const val DEFAULT_EAGER_MONTHS = 3
private const val DEFAULT_PREFETCH_DEBOUNCE_MS = 300L

private data class ViewportConfig(
    val widthPx: Int = 0,
    val rowHeightPx: Int = 0,
    val gapPx: Int = 0,
    val todayLabel: String = "",
    val yesterdayLabel: String = "",
)

@HiltViewModel
class TimelineViewModel @Inject constructor(
    private val repository: TimelineRepository,
    private val preferences: AppPreferences,
) : ViewModel() {

    internal var ioDispatcher: CoroutineDispatcher = Dispatchers.IO
    internal var computeDispatcher: CoroutineDispatcher = Dispatchers.Default
    internal var prefetchDebounceMs: Long = DEFAULT_PREFETCH_DEBOUNCE_MS

    private val _uiState = MutableStateFlow(TimelineUiState())
    val uiState: StateFlow<TimelineUiState> = _uiState.asStateFlow()

    private val storeMutex = Mutex()
    private val pageLoadMutex = Mutex()
    private val inFlight = ConcurrentHashMap<String, Deferred<Either<String, List<TimelineAsset>>>>()

    private var store = TimelineBucketStore()
    private var memories: List<Memory> = emptyList()
    private var viewport = ViewportConfig()
    private var partnerId: String? = null
    private var showPartnerPhotos: Boolean = true
    private var initialized = false
    private var focusRequestSeq = 0
    private var lastSelectedAssetId: String? = null
    private var lastSelectedMemoryId: String? = null
    private var prefetchJob: Job? = null
    private var bridgeOlderJob: Job? = null
    private var bridgeNewerJob: Job? = null

    fun initialize(partnerId: String? = null, partnerName: String? = null) {
        if (initialized) return
        initialized = true
        this.partnerId = partnerId
        showPartnerPhotos = if (partnerId == null) preferences.get(SHOW_PARTNER_PHOTOS_IN_TIMELINE) else true
        _uiState.update {
            it.copy(
                partnerName = partnerName,
                hostName = preferences.hostName,
                apiKey = preferences.get(API_KEY),
                loadEdited = preferences.get(SLIDER_LOAD_EDITED_PHOTO),
                forceOriginalVideo = preferences.get(SLIDER_FORCE_ORIGINAL_VIDEO),
            )
        }
        observeTimelinePreferences(
            scope = viewModelScope,
            preferences = preferences,
            isOwnTimeline = partnerId == null,
            onEditedChanged = { value -> _uiState.update { it.copy(loadEdited = value) } },
            onForceOriginalVideoChanged = { value -> _uiState.update { it.copy(forceOriginalVideo = value) } },
            onPartnerToggleChanged = { value ->
                if (value != showPartnerPhotos) {
                    showPartnerPhotos = value
                    refreshFromScratch()
                }
            },
        )
        viewModelScope.launch { loadInitial() }
    }

    fun onAction(action: TimelineAction) {
        when (action) {
            is TimelineAction.SetViewport -> {
                val updated = ViewportConfig(
                    widthPx = action.widthPx,
                    rowHeightPx = action.rowHeightPx,
                    gapPx = action.gapPx,
                    todayLabel = action.todayLabel,
                    yesterdayLabel = action.yesterdayLabel,
                )
                if (updated != viewport) {
                    viewport = updated
                    viewModelScope.launch { recomputeLayout() }
                }
            }
            is TimelineAction.FocusAsset -> {
                lastSelectedAssetId = action.assetId
                lastSelectedMemoryId = null
                prefetchJob?.cancel()
                prefetchJob = viewModelScope.launch {
                    delay(prefetchDebounceMs)
                    val keys = store.neighborKeysFor(action.dayKey)
                    coroutineScope { keys.map { key -> async { loadBucket(key) } }.awaitAll() }
                }
            }
            is TimelineAction.FocusMemory -> lastSelectedMemoryId = action.memoryId
            is TimelineAction.LoadOlderFromFocus -> bridgeBucket {
                store.nextOlderUnloadedBucket(action.dayKey)?.timeBucket
            }
            is TimelineAction.LoadNewerFromFocus -> bridgeBucket(newer = true) {
                store.nextNewerUnloadedBucket(action.dayKey)?.timeBucket
            }
            TimelineAction.LoadMoreNearEnd -> bridgeBucket {
                store.nextOlderUnloadedBucket()?.timeBucket
            }
            is TimelineAction.JumpToMonth -> viewModelScope.launch {
                val resolved = store.resolveBucketKey(action.monthKey) ?: action.monthKey
                val keys = store.neighborKeysFor(resolved)
                coroutineScope { keys.map { key -> async { loadBucket(key) } }.awaitAll() }
                val dayKey = store.newestDayKeyForBucket(resolved)
                _uiState.update {
                    it.copy(
                        activeMonthKey = resolved,
                        focusRequest = TimelineFocusRequest(
                            TimelineFocusTarget.Month(resolved, dayKey, action.focusMosaic),
                            ++focusRequestSeq,
                        ),
                    )
                }
            }
            is TimelineAction.VisibleMonthChanged -> _uiState.update { it.copy(activeMonthKey = action.monthKey) }
            TimelineAction.ConsumeFocusRequest -> _uiState.update { it.copy(focusRequest = null) }
            TimelineAction.Refresh -> refreshFromScratch()
            TimelineAction.ClearError -> _uiState.update { it.copy(errorMessage = null) }
        }
    }

    fun sliderSeedForAsset(assetId: String): TimelineSliderSeed? {
        val snapshot = store
        val bucketKey = snapshot.bucketKeyForAsset(assetId)
        val initialAssets = bucketKey?.let { snapshot.assetsAroundBucket(it) }.orEmpty()
        if (initialAssets.isEmpty()) return null
        lastSelectedAssetId = assetId
        lastSelectedMemoryId = null

        val seenIds = initialAssets.map { it.id }.toMutableSet()
        var lastBucketKey: String? = initialAssets.lastOrNull()?.let { snapshot.bucketKeyForAsset(it.id) }
        val loadMore: suspend () -> Pair<List<Asset>, Boolean> = {
            pageLoadMutex.withLock {
                val nextBucket = lastBucketKey?.let { store.nextBucketAfter(it) }
                if (nextBucket == null) {
                    emptyList<Asset>() to false
                } else {
                    loadBucket(nextBucket.timeBucket)
                    lastBucketKey = nextBucket.timeBucket
                    val loaded = store.loadedAssets[nextBucket.timeBucket].orEmpty()
                        .filter { seenIds.add(it.id) }
                        .map { it.toPartialAsset() }
                    val hasMore = loaded.isNotEmpty() && store.nextBucketAfter(nextBucket.timeBucket) != null
                    loaded to hasMore
                }
            }
        }
        return TimelineSliderSeed(
            initialAssets = initialAssets.map { it.toPartialAsset() },
            startAssetId = assetId,
            loadMore = loadMore,
        )
    }

    fun onReturnFromSlider(assetId: String? = null, memoryId: String? = null) {
        if (assetId != null) {
            lastSelectedAssetId = assetId
            lastSelectedMemoryId = null
            _uiState.update {
                it.copy(
                    focusRequest = TimelineFocusRequest(
                        TimelineFocusTarget.Asset(assetId, scrollToPosition = false),
                        ++focusRequestSeq,
                    ),
                )
            }
        } else if (memoryId != null) {
            lastSelectedMemoryId = memoryId
            _uiState.update {
                it.copy(
                    focusRequest = TimelineFocusRequest(
                        TimelineFocusTarget.Memory(memoryId),
                        ++focusRequestSeq,
                    ),
                )
            }
        }
    }

    fun memoryById(memoryId: String): Memory? = memories.firstOrNull { it.id == memoryId }

    private fun refreshFromScratch() {
        prefetchJob?.cancel()
        bridgeOlderJob?.cancel()
        bridgeNewerJob?.cancel()
        inFlight.clear()
        store = TimelineBucketStore()
        memories = emptyList()
        lastSelectedAssetId = null
        lastSelectedMemoryId = null
        _uiState.update {
            it.copy(
                buckets = emptyList(),
                items = emptyList(),
                neighbors = emptyMap(),
                days = emptyList(),
                activeMonthKey = null,
                focusRequest = null,
                isLoading = true,
                errorMessage = null,
            )
        }
        viewModelScope.launch { loadInitial() }
    }

    private suspend fun loadInitial(eagerMonths: Int = DEFAULT_EAGER_MONTHS) {
        _uiState.update { it.copy(isLoading = true, errorMessage = null) }
        coroutineScope {
            val bucketsJob = async {
                withContext(ioDispatcher) { repository.loadBuckets(partnerId, showPartnerPhotos) }
            }
            val memoriesJob = async {
                if (partnerId == null) {
                    withContext(ioDispatcher) { repository.loadMemories() }
                } else {
                    Either.Right(emptyList())
                }
            }
            memoriesJob.await().fold(
                { Timber.w("Failed to load memories: %s", it) },
                { loadedMemories -> memories = loadedMemories },
            )
            bucketsJob.await().fold(
                { message -> _uiState.update { it.copy(isLoading = false, errorMessage = message) } },
                { buckets ->
                    store = TimelineBucketStore(buckets = buckets)
                    _uiState.update {
                        it.copy(
                            buckets = buckets,
                            activeMonthKey = buckets.firstOrNull()?.timeBucket,
                        )
                    }
                    buckets.take(eagerMonths).map { b -> async { loadBucket(b.timeBucket) } }.awaitAll()
                    recomputeLayout()
                    _uiState.update { it.copy(isLoading = false) }
                },
            )
        }
    }

    private suspend fun loadBucket(timeBucket: String): Either<String, List<TimelineAsset>> {
        store.loadedAssets[timeBucket]?.let { return Either.Right(it) }
        val deferred = inFlight.computeIfAbsent(timeBucket) {
            viewModelScope.async(ioDispatcher) {
                try {
                    repository.loadBucketAssets(timeBucket, partnerId, showPartnerPhotos).also { result ->
                        result.fold(
                            { message -> _uiState.update { it.copy(errorMessage = message) } },
                            { assets ->
                                storeMutex.withLock {
                                    store = store.copy(loadedAssets = store.loadedAssets + (timeBucket to assets))
                                }
                                recomputeLayout()
                            },
                        )
                    }
                } finally {
                    inFlight.remove(timeBucket)
                }
            }
        }
        return deferred.await()
    }

    private suspend fun recomputeLayout() {
        val currentViewport = viewport
        if (currentViewport.widthPx <= 0 || currentViewport.rowHeightPx <= 0) return
        val computed = withContext(computeDispatcher) {
            computeTimelineLayout(store, memories, currentViewport)
        }
        _uiState.update {
            it.copy(
                items = computed.first,
                neighbors = computed.second,
                days = computed.third,
            )
        }
    }

    private fun bridgeBucket(newer: Boolean = false, pickBucket: () -> String?) {
        val existing = if (newer) bridgeNewerJob else bridgeOlderJob
        if (existing?.isActive == true) return
        val targetBucket = pickBucket() ?: return
        val job = viewModelScope.launch {
            _uiState.update { it.copy(isLoadingMore = true) }
            loadBucket(targetBucket)
            _uiState.update { it.copy(isLoadingMore = false) }
        }
        if (newer) bridgeNewerJob = job else bridgeOlderJob = job
    }
}

private fun observeTimelinePreferences(
    scope: kotlinx.coroutines.CoroutineScope,
    preferences: AppPreferences,
    isOwnTimeline: Boolean,
    onEditedChanged: (Boolean) -> Unit,
    onForceOriginalVideoChanged: (Boolean) -> Unit,
    onPartnerToggleChanged: (Boolean) -> Unit,
) {
    scope.launch { preferences.observe(SLIDER_LOAD_EDITED_PHOTO).drop(1).collectLatest(onEditedChanged) }
    scope.launch {
        preferences.observe(SLIDER_FORCE_ORIGINAL_VIDEO).drop(1).collectLatest(onForceOriginalVideoChanged)
    }
    if (isOwnTimeline) {
        scope.launch {
            preferences.observe(SHOW_PARTNER_PHOTOS_IN_TIMELINE).drop(1).collectLatest(onPartnerToggleChanged)
        }
    }
}

private fun computeTimelineLayout(
    snapshot: TimelineBucketStore,
    currentMemories: List<Memory>,
    viewport: ViewportConfig,
): Triple<List<TimelineMosaicItem>, Map<String, TimelineFocusNeighbors>, List<TimelineDay>> {
    val days = snapshot.orderedLoadedAssets().toTimelineDays()
    val items = TimelineMosaicLayoutEngine.layout(
        days = days,
        contentWidthPx = viewport.widthPx,
        rowHeightPx = viewport.rowHeightPx,
        gapPx = viewport.gapPx,
        dayLabel = { day ->
            TimelineDateFormatter.dayLabel(
                date = day.date,
                todayLabel = viewport.todayLabel,
                yesterdayLabel = viewport.yesterdayLabel,
            )
        },
    )
    val neighbors = TimelineMosaicLayoutEngine.buildFocusNeighbors(items) { from, to ->
        snapshot.hasUnloadedBucketBetween(from, to)
    }
    val itemsWithMemories = if (currentMemories.isNotEmpty()) {
        listOf(TimelineMosaicItem.MemoriesRow(currentMemories)) + items
    } else {
        items
    }
    return Triple(itemsWithMemories, neighbors, days)
}
