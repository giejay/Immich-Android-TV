package nl.giejay.android.tv.immich.timeline

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import arrow.core.Either
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineStart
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
import nl.giejay.android.tv.immich.ui.components.mosaic.MosaicNeighbors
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

    @Volatile
    private var loadGeneration = 0L
    private var focusRequestSeq = 0
    private var initialLoadJob: Job? = null
    private var jumpJob: Job? = null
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
        val gen = loadGeneration
        initialLoadJob = viewModelScope.launch { loadInitial(gen) }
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
                    val gen = loadGeneration
                    viewModelScope.launch { recomputeLayout(gen) }
                }
            }
            is TimelineAction.FocusAsset -> {
                _uiState.update { it.copy(lastFocusedAssetId = action.assetId, lastFocusedMemoryId = null) }
                val gen = loadGeneration
                prefetchJob?.cancel()
                prefetchJob = viewModelScope.launch {
                    delay(prefetchDebounceMs)
                    val keys = storeMutex.withLock { store.neighborKeysFor(action.dayKey) }
                    coroutineScope { keys.map { key -> async { loadBucket(key, gen) } }.awaitAll() }
                }
            }
            is TimelineAction.FocusMemory -> _uiState.update {
                it.copy(lastFocusedMemoryId = action.memoryId, lastFocusedAssetId = null)
            }
            is TimelineAction.LoadOlderFromFocus -> bridgeBucket {
                store.nextOlderUnloadedBucket(action.dayKey)?.timeBucket
            }
            is TimelineAction.LoadNewerFromFocus -> bridgeBucket(newer = true) {
                store.nextNewerUnloadedBucket(action.dayKey)?.timeBucket
            }
            TimelineAction.LoadMoreNearEnd -> bridgeBucket { store.nextOlderUnloadedBucket()?.timeBucket }
            is TimelineAction.JumpToMonth -> launchJumpToMonth(action.monthKey, action.focusMosaic)
            is TimelineAction.VisibleMonthChanged -> _uiState.update { it.copy(activeMonthKey = action.monthKey) }
            TimelineAction.ConsumeFocusRequest -> _uiState.update { it.copy(focusRequest = null) }
            TimelineAction.Refresh -> refreshFromScratch()
        }
    }

    private fun launchJumpToMonth(monthKey: String, focusMosaic: Boolean) {
        val gen = loadGeneration
        jumpJob?.cancel()
        _uiState.update { it.copy(lastFocusedAssetId = null, lastFocusedMemoryId = null) }
        jumpJob = viewModelScope.launch {
            val resolved = storeMutex.withLock { store.resolveBucketKey(monthKey) ?: monthKey }
            val keys = storeMutex.withLock { store.neighborKeysFor(resolved) }
            coroutineScope { keys.map { key -> async { loadBucket(key, gen) } }.awaitAll() }
            if (gen != loadGeneration) return@launch
            val dayKey = storeMutex.withLock { store.newestDayKeyForBucket(resolved) }
            _uiState.update {
                it.copy(
                    activeMonthKey = resolved,
                    focusRequest = TimelineFocusRequest(
                        TimelineFocusTarget.Month(resolved, dayKey, focusMosaic),
                        ++focusRequestSeq,
                    ),
                )
            }
        }
    }

    fun sliderSeedForAsset(assetId: String): TimelineSliderSeed? {
        val snapshot = store
        val bucketKey = snapshot.bucketKeyForAsset(assetId)
        val initialAssets = bucketKey?.let { snapshot.assetsAroundBucket(it) }.orEmpty()
        if (initialAssets.isEmpty()) return null
        _uiState.update { it.copy(lastFocusedAssetId = assetId, lastFocusedMemoryId = null) }

        val gen = loadGeneration
        val seenIds = initialAssets.map { it.id }.toMutableSet()
        var lastBucketKey: String? = initialAssets.lastOrNull()?.let { snapshot.bucketKeyForAsset(it.id) }
        val loadMore: suspend () -> Pair<List<Asset>, Boolean> = {
            pageLoadMutex.withLock {
                val nextBucket = if (gen == loadGeneration) lastBucketKey?.let { store.nextBucketAfter(it) } else null
                if (nextBucket == null) {
                    emptyList<Asset>() to false
                } else {
                    loadBucket(nextBucket.timeBucket, gen)
                    if (gen != loadGeneration) {
                        emptyList<Asset>() to false
                    } else {
                        lastBucketKey = nextBucket.timeBucket
                        val loaded = storeMutex.withLock { store.loadedAssets[nextBucket.timeBucket].orEmpty() }
                            .filter { seenIds.add(it.id) }
                            .map { it.toPartialAsset() }
                        val hasMore = loaded.isNotEmpty() && store.nextBucketAfter(nextBucket.timeBucket) != null
                        loaded to hasMore
                    }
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
            _uiState.update {
                it.copy(
                    lastFocusedAssetId = assetId,
                    lastFocusedMemoryId = null,
                    focusRequest = TimelineFocusRequest(
                        TimelineFocusTarget.Asset(assetId),
                        ++focusRequestSeq,
                    ),
                )
            }
        } else if (memoryId != null) {
            _uiState.update {
                it.copy(
                    lastFocusedMemoryId = memoryId,
                    lastFocusedAssetId = null,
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
        val gen = ++loadGeneration
        initialLoadJob?.cancel()
        jumpJob?.cancel()
        prefetchJob?.cancel()
        bridgeOlderJob?.cancel()
        bridgeNewerJob?.cancel()
        inFlight.values.forEach { it.cancel() }
        inFlight.clear()
        _uiState.update {
            it.copy(
                buckets = emptyList(),
                items = emptyList(),
                neighbors = emptyMap(),
                days = emptyList(),
                activeMonthKey = null,
                lastFocusedAssetId = null,
                lastFocusedMemoryId = null,
                focusRequest = null,
                isLoading = true,
                errorMessage = null,
            )
        }
        initialLoadJob = viewModelScope.launch {
            storeMutex.withLock {
                if (gen != loadGeneration) return@withLock
                store = TimelineBucketStore()
                memories = emptyList()
            }
            loadInitial(gen)
        }
    }

    private suspend fun loadInitial(generation: Long, eagerMonths: Int = DEFAULT_EAGER_MONTHS) {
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
                { loadedMemories ->
                    storeMutex.withLock {
                        if (generation == loadGeneration) memories = loadedMemories
                    }
                },
            )
            bucketsJob.await().fold(
                { message ->
                    if (generation == loadGeneration) {
                        _uiState.update { it.copy(isLoading = false, errorMessage = message) }
                    }
                },
                { buckets ->
                    if (generation != loadGeneration) return@fold
                    storeMutex.withLock {
                        if (generation != loadGeneration) return@fold
                        store = TimelineBucketStore(buckets = buckets)
                    }
                    _uiState.update {
                        it.copy(
                            buckets = buckets,
                            activeMonthKey = buckets.firstOrNull()?.timeBucket,
                        )
                    }
                    buckets.take(eagerMonths).map { b -> async { loadBucket(b.timeBucket, generation) } }.awaitAll()
                    recomputeLayout(generation)
                    if (generation == loadGeneration) _uiState.update { it.copy(isLoading = false) }
                },
            )
        }
    }

    private suspend fun loadBucket(timeBucket: String, generation: Long): Either<String, List<TimelineAsset>> {
        val cached = storeMutex.withLock { store.loadedAssets[timeBucket] }
        return when {
            generation != loadGeneration -> Either.Right(emptyList())
            cached != null -> Either.Right(cached)
            else -> {
                val candidate = viewModelScope.async(ioDispatcher, start = CoroutineStart.LAZY) {
                    if (generation != loadGeneration) {
                        Either.Right(emptyList())
                    } else {
                        repository.loadBucketAssets(timeBucket, partnerId, showPartnerPhotos).also { result ->
                            if (generation == loadGeneration) {
                                result.fold(
                                    { message -> _uiState.update { it.copy(errorMessage = message) } },
                                    { assets ->
                                        storeMutex.withLock {
                                            if (generation == loadGeneration) {
                                                store = store.copy(
                                                    loadedAssets = store.loadedAssets + (timeBucket to assets),
                                                )
                                            }
                                        }
                                        recomputeLayout(generation)
                                    },
                                )
                            }
                        }
                    }
                }
                val existing = inFlight.putIfAbsent(timeBucket, candidate)
                val active = if (existing == null) candidate else existing.also { candidate.cancel() }
                try {
                    active.await()
                } finally {
                    if (existing == null) inFlight.remove(timeBucket, candidate)
                }
            }
        }
    }

    private suspend fun recomputeLayout(generation: Long) {
        val currentViewport = viewport
        if (currentViewport.widthPx <= 0 || currentViewport.rowHeightPx <= 0 || generation != loadGeneration) return
        val (storeSnapshot, memoriesSnapshot) = storeMutex.withLock { store to memories }
        val computed = withContext(computeDispatcher) {
            computeTimelineLayout(storeSnapshot, memoriesSnapshot, currentViewport)
        }
        if (generation == loadGeneration) {
            _uiState.update {
                it.copy(
                    items = computed.first,
                    neighbors = computed.second,
                    days = computed.third,
                )
            }
        }
    }

    private fun bridgeBucket(newer: Boolean = false, pickBucket: () -> String?) {
        val existing = if (newer) bridgeNewerJob else bridgeOlderJob
        if (existing?.isActive == true) return
        val gen = loadGeneration
        val targetBucket = pickBucket() ?: return
        val job = viewModelScope.launch { loadBucket(targetBucket, gen) }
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
): Triple<List<TimelineMosaicItem>, Map<String, MosaicNeighbors>, List<TimelineDay>> {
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
