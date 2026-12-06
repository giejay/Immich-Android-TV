package nl.giejay.android.tv.immich.assets.feed

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import nl.giejay.android.tv.immich.api.model.Asset
import nl.giejay.android.tv.immich.shared.prefs.AppPreferences
import javax.inject.Inject
import kotlin.coroutines.ContinuationInterceptor

/**
 * Registry for the four asset feeds. Each source gets its controller on first use so opening Home
 * does not fire four search queries at once, and each keeps its own page counter and scroll state
 * until the Home screen goes away.
 */
@HiltViewModel
class AssetFeedsViewModel @Inject constructor(
    private val repository: AssetFeedRepository,
    private val preferences: AppPreferences,
) : ViewModel() {

    private val controllers = mutableMapOf<AssetFeedSource, AssetSourceController>()

    /**
     * The dispatcher the controllers' state is confined to. The slideshow fetches from its own IO
     * scope, so [loadMoreAssetsForSlider] hops here first: the registry and a controller's page
     * counter may only be touched on this dispatcher.
     */
    private val dispatcher =
        viewModelScope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher

    /** Starts loading [source] the first time it is asked for; call from a `remember` keyed on it. */
    fun stateFor(source: AssetFeedSource): StateFlow<AssetFeedUiState> = controller(source).uiState

    fun onAction(source: AssetFeedSource, action: AssetFeedAction) = controller(source).onAction(action)

    fun currentAssets(source: AssetFeedSource): List<Asset> =
        controllers[source]?.currentAssets().orEmpty()

    /** Keeps the caller's job, so leaving the slideshow still cancels the page it asked for. */
    suspend fun loadMoreAssetsForSlider(source: AssetFeedSource): Pair<List<Asset>, Boolean> =
        withContext(dispatcher) {
            controllers[source]?.loadMoreAssetsForSlider() ?: (emptyList<Asset>() to false)
        }

    private fun controller(source: AssetFeedSource): AssetSourceController =
        controllers.getOrPut(source) {
            AssetSourceController(source, repository, preferences, viewModelScope)
        }
}
