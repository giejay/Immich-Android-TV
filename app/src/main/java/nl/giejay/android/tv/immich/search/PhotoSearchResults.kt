package nl.giejay.android.tv.immich.search

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.flow.first
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.api.model.Asset
import nl.giejay.android.tv.immich.api.util.ApiUtil
import nl.giejay.android.tv.immich.ui.components.ImmichAsyncImage
import nl.giejay.android.tv.immich.ui.components.tvSelectable
import nl.giejay.android.tv.immich.ui.theme.ImmichTheme
import java.text.DateFormat
import java.util.Locale

internal const val RESULT_COLUMNS = 6
private const val TILE_ASPECT_RATIO = 1.4f
private const val CAPTION_SCRIM_ALPHA = 0.75f
private const val DURATION_PARTS = 3
private val CaptionScrim = Brush.verticalGradient(
    listOf(Color.Transparent, Color.Black.copy(alpha = CAPTION_SCRIM_ALPHA)),
)
private val BADGE_ICON_SIZE = 8.dp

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

/** A landscape thumbnail; the focused one names the file and says when and where it was taken. */
@Composable
private fun SearchResultTile(asset: Asset, onAsset: (Asset) -> Unit, modifier: Modifier) {
    var focused by remember { mutableStateOf(false) }
    Box(
        modifier = modifier
            .aspectRatio(TILE_ASPECT_RATIO)
            .testTag("photo_search_result_${asset.id}")
            .tvSelectable(shape = ImmichTheme.shapes.thumbnail, onFocusChanged = { focused = it }) { onAsset(asset) }
            .background(ImmichTheme.colors.surface),
    ) {
        ImmichAsyncImage(
            url = ApiUtil.getThumbnailUrl(asset.id, "thumbnail"),
            contentDescription = asset.originalFileName,
            modifier = Modifier.fillMaxSize(),
        )
        videoDurationLabel(asset.duration)?.let { duration ->
            DurationBadge(duration, Modifier.align(Alignment.BottomEnd).padding(ImmichTheme.spacing.xs))
        }
        if (focused) TileCaption(asset, Modifier.align(Alignment.BottomStart))
    }
}

@Composable
private fun DurationBadge(duration: String, modifier: Modifier) {
    Row(
        modifier = modifier
            .background(ImmichTheme.colors.scrim, ImmichTheme.shapes.pill)
            .padding(horizontal = ImmichTheme.spacing.xs, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ImmichTheme.spacing.xxs),
    ) {
        Icon(
            painterResource(R.drawable.ic_bento_play),
            null,
            tint = Color.White,
            modifier = Modifier.size(BADGE_ICON_SIZE),
        )
        Text(duration, style = ImmichTheme.typography.caption, color = Color.White, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun TileCaption(asset: Asset, modifier: Modifier) {
    val locale = LocalConfiguration.current.locales[0]
    val taken = (asset.exifInfo?.dateTimeOriginal ?: asset.fileCreatedAt)
        ?.let { DateFormat.getDateInstance(DateFormat.MEDIUM, locale).format(it) }
    val details = listOfNotNull(taken, asset.exifInfo?.city?.takeIf(String::isNotBlank)).joinToString(" · ")
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(CaptionScrim)
            .padding(ImmichTheme.spacing.xs),
    ) {
        asset.originalFileName?.let {
            Text(
                it,
                style = ImmichTheme.typography.caption,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (details.isNotEmpty()) {
            Text(
                details,
                style = ImmichTheme.typography.caption,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** `0:00:24.000000` → `0:24`, `1:02:03.5` → `1:02:03`; null for photos and unreadable values. */
internal fun videoDurationLabel(raw: String?): String? {
    val parts = raw?.substringBefore('.')?.split(':')?.mapNotNull(String::toIntOrNull)
    if (parts == null || parts.size != DURATION_PARTS) return null
    val (hours, minutes, seconds) = parts
    return when {
        hours == 0 && minutes == 0 && seconds == 0 -> null
        hours > 0 -> String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, seconds)
        else -> String.format(Locale.ROOT, "%d:%02d", minutes, seconds)
    }
}
