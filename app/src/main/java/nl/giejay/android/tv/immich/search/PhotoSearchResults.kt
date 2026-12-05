package nl.giejay.android.tv.immich.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.flow.first
import nl.giejay.android.tv.immich.api.model.Asset
import nl.giejay.android.tv.immich.api.util.ApiUtil
import nl.giejay.android.tv.immich.ui.components.ImmichAsyncImage
import nl.giejay.android.tv.immich.ui.components.tvSelectable
import nl.giejay.android.tv.immich.ui.theme.ImmichTheme

internal const val RESULT_COLUMNS = 4

@Composable
internal fun SearchResultRow(
    assets: List<Asset>,
    returningAssetId: String?,
    onFocusRestored: () -> Unit,
    onAsset: (Asset) -> Unit,
) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    Row(horizontalArrangement = Arrangement.spacedBy(ImmichTheme.spacing.sm)) {
        assets.forEach { asset ->
            val focus = remember(asset.id) { FocusRequester() }
            val restoreFocus = asset.id == returningAssetId
            SearchResultTile(asset, onAsset, Modifier.weight(1f).focusRequester(focus))
            LaunchedEffect(restoreFocus) {
                if (restoreFocus) {
                    lifecycle.currentStateFlow.first { it.isAtLeast(Lifecycle.State.RESUMED) }
                    withFrameNanos { }
                    if (focus.requestFocus()) onFocusRestored()
                }
            }
        }
        repeat(RESULT_COLUMNS - assets.size) {
            Spacer(Modifier.weight(1f))
        }
    }
}

@Composable
private fun SearchResultTile(asset: Asset, onAsset: (Asset) -> Unit, modifier: Modifier) {
    ImmichAsyncImage(
        url = ApiUtil.getThumbnailUrl(asset.id, "thumbnail"),
        contentDescription = asset.originalFileName,
        modifier = modifier.aspectRatio(1f).testTag("photo_search_result_${asset.id}").tvSelectable { onAsset(asset) },
    )
}
