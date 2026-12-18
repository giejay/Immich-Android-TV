package nl.giejay.android.tv.immich.settings.prefs

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.ui.theme.ImmichTheme

private const val PREVIEW_WIDTH_DP = 216
private const val PREVIEW_HEIGHT_DP = 122
private const val PREVIEW_TEXT_ALPHA = 0.75f

/** The right-hand sample photo card in [SlideshowSettingsPane], showing the overlay in place. */
@Composable
internal fun LivePreviewCard() {
    val colors = ImmichTheme.colors
    Column(
        modifier = Modifier.width(PREVIEW_WIDTH_DP.dp),
        verticalArrangement = Arrangement.spacedBy(ImmichTheme.spacing.xs),
    ) {
        Text(
            text = stringResource(R.string.settings_live_preview).uppercase(),
            style = ImmichTheme.typography.caption,
            color = colors.muted,
            letterSpacing = 1.sp,
        )
        // The overlay text sits on the photo, as it will in the slideshow, instead of in a card
        // below it: the point of the preview is to show the finished frame.
        Box(
            modifier = Modifier
                .testTag("slideshow_live_preview")
                .fillMaxWidth()
                .height(PREVIEW_HEIGHT_DP.dp)
                .clip(ImmichTheme.shapes.card),
        ) {
            Image(
                painter = painterResource(R.drawable.overlay_preview_sample),
                contentDescription = stringResource(R.string.settings_live_preview),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(horizontal = ImmichTheme.spacing.sm, vertical = ImmichTheme.spacing.xs),
            ) {
                Text(
                    text = stringResource(R.string.settings_preview_date),
                    style = ImmichTheme.typography.body.copy(fontSize = 12.sp),
                    color = Color.White,
                )
                Text(
                    text = stringResource(R.string.settings_preview_place),
                    style = ImmichTheme.typography.caption,
                    color = Color.White.copy(alpha = PREVIEW_TEXT_ALPHA),
                    maxLines = 1,
                )
            }
        }
        Text(
            text = stringResource(R.string.settings_live_preview_hint),
            style = ImmichTheme.typography.caption,
            color = colors.muted,
        )
    }
}
