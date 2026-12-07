package nl.giejay.android.tv.immich.slider

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.ui.components.ImmichAsyncImage
import nl.giejay.android.tv.immich.ui.components.TvPillButton
import nl.giejay.android.tv.immich.ui.theme.ImmichTheme

private val SHEET_WIDTH_DP = 320.dp
private val SHEET_MARGIN_DP = 16.dp
private val SHEET_RADIUS_DP = 16.dp
private val SHEET_PAD_H_DP = 22.dp
private val SHEET_PAD_V_DP = 16.dp
private val SECTION_ICON_BOX_DP = 22.dp
private val SECTION_ICON_DP = 11.dp
private val PERSON_AVATAR_DP = 18.dp
private const val SCRIM_ALPHA = 0.45f
private const val SHEET_BG_ALPHA = 0.92f
private const val BADGE_BG_ALPHA = 0.14f
private const val DIVIDER_ALPHA = 0.08f
private const val ICON_BG_ALPHA = 0.07f

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PhotoDetailsSheet(
    state: PhotoDetailsUiState,
    onResume: () -> Unit,
    onOpenAlbum: (PhotoDetailAlbum) -> Unit,
    onShowFolder: (String) -> Unit,
    onOpenPerson: (PhotoDetailPerson) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!state.isOpen) return
    val colors = ImmichTheme.colors
    val resumeRequester = remember { FocusRequester() }

    BackHandler(enabled = state.isOpen, onBack = onResume)
    LaunchedEffect(state.isOpen, state.assetId) {
        withFrameNanos { }
        runCatching { resumeRequester.requestFocus() }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.scrim.copy(alpha = SCRIM_ALPHA))
            .testTag("photo_details_sheet"),
        contentAlignment = Alignment.CenterEnd,
    ) {
        Column(
            modifier = Modifier
                .padding(SHEET_MARGIN_DP)
                .width(SHEET_WIDTH_DP)
                .fillMaxHeight()
                .clip(RoundedCornerShape(SHEET_RADIUS_DP))
                .background(colors.surface.copy(alpha = SHEET_BG_ALPHA))
                .border(1.dp, colors.border, RoundedCornerShape(SHEET_RADIUS_DP))
                .padding(horizontal = SHEET_PAD_H_DP, vertical = SHEET_PAD_V_DP),
        ) {
            DetailsHeader(state)
            Spacer(modifier = Modifier.height(ImmichTheme.spacing.sm))
            DetailsBody(
                state = state,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
            )
            Spacer(modifier = Modifier.height(ImmichTheme.spacing.sm))
            DetailsActions(
                state = state,
                resumeRequester = resumeRequester,
                onResume = onResume,
                onOpenAlbum = onOpenAlbum,
                onShowFolder = onShowFolder,
                onOpenPerson = onOpenPerson,
            )
        }
    }
}

@Composable
private fun DetailsHeader(state: PhotoDetailsUiState) {
    val colors = ImmichTheme.colors
    val subtitle = listOf(state.fileName, state.counterText)
        .filter { it.isNotBlank() }
        .joinToString(" · ")
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.details_title),
                style = ImmichTheme.typography.title,
                color = colors.onSurface,
            )
            if (subtitle.isNotEmpty()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = ImmichTheme.typography.caption.copy(fontFamily = FontFamily.Monospace),
                    color = colors.muted,
                )
            }
        }
        if (state.isPaused) {
            Box(
                modifier = Modifier
                    .clip(ImmichTheme.shapes.pill)
                    .background(colors.accent.copy(alpha = BADGE_BG_ALPHA))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            ) {
                Text(
                    text = stringResource(R.string.details_paused),
                    style = ImmichTheme.typography.caption.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.accent,
                )
            }
        }
    }
}

@Composable
private fun DetailsBody(state: PhotoDetailsUiState, modifier: Modifier = Modifier) {
    val colors = ImmichTheme.colors
    Column(modifier = modifier) {
        if (state.isLoading && state.dateTimeText == null && state.errorMessage == null) {
            Text(
                text = stringResource(R.string.details_loading),
                style = ImmichTheme.typography.body,
                color = colors.muted,
                modifier = Modifier.padding(vertical = ImmichTheme.spacing.md),
            )
        } else if (state.errorMessage != null && state.dateTimeText == null) {
            Text(
                text = state.errorMessage.ifBlank { stringResource(R.string.details_error) },
                style = ImmichTheme.typography.body,
                color = colors.muted,
                modifier = Modifier.padding(vertical = ImmichTheme.spacing.md),
            )
        }
        DetailsMetadataSections(state)
    }
}

@Composable
private fun DetailsMetadataSections(state: PhotoDetailsUiState) {
    PrimaryMetadataSections(state)
    SecondaryMetadataSections(state)
}

@Composable
private fun PrimaryMetadataSections(state: PhotoDetailsUiState) {
    if (state.dateTimeText != null) {
        DetailSection(R.drawable.ic_bento_calendar, stringResource(R.string.details_when)) {
            PrimaryValue(state.dateTimeText)
            state.relativeAgeText?.let { SecondaryValue(it) }
        }
    }
    if (state.locationText != null || state.coordinatesText != null) {
        DetailSection(R.drawable.ic_bento_location, stringResource(R.string.details_where)) {
            state.locationText?.let { PrimaryValue(it) }
            state.coordinatesText?.let { SecondaryValue(it) }
        }
    }
    if (state.cameraTitle != null || state.cameraSpecs != null) {
        DetailSection(R.drawable.ic_bento_camera, stringResource(R.string.details_camera)) {
            state.cameraTitle?.let { PrimaryValue(it) }
            state.cameraSpecs?.let { SecondaryValue(it) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SecondaryMetadataSections(state: PhotoDetailsUiState) {
    if (state.people.isNotEmpty()) {
        DetailSection(R.drawable.ic_bento_people, stringResource(R.string.details_people)) {
            Spacer(modifier = Modifier.height(4.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                state.people.forEach { PersonBadgeChip(it) }
            }
        }
    }
    if (state.description != null) {
        DetailSection(R.drawable.ic_bento_description, stringResource(R.string.details_description)) {
            PrimaryValue(state.description)
        }
    }
    if (state.albums.isNotEmpty() || state.folderPath != null) {
        DetailSection(R.drawable.ic_bento_albums, stringResource(R.string.details_in_albums)) {
            if (state.albums.isNotEmpty()) {
                PrimaryValue(state.albums.joinToString(" · ") { it.name })
            }
            state.folderPath?.let { SecondaryValue(it, monospace = true) }
        }
    }
}

@Composable
private fun DetailSection(
    @DrawableRes iconRes: Int,
    title: String,
    content: @Composable () -> Unit,
) {
    val colors = ImmichTheme.colors
    HorizontalDivider(color = colors.onSurface.copy(alpha = DIVIDER_ALPHA))
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 7.dp),
        horizontalArrangement = Arrangement.spacedBy(9.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .size(SECTION_ICON_BOX_DP)
                .clip(RoundedCornerShape(6.dp))
                .background(colors.onSurface.copy(alpha = ICON_BG_ALPHA)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = colors.onSurface,
                modifier = Modifier.size(SECTION_ICON_DP),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title.uppercase(),
                style = ImmichTheme.typography.caption.copy(fontWeight = FontWeight.SemiBold),
                color = colors.muted,
            )
            Spacer(modifier = Modifier.height(2.dp))
            content()
        }
    }
}

@Composable
private fun PersonBadgeChip(person: PhotoDetailPerson) {
    Row(
        modifier = Modifier
            .clip(ImmichTheme.shapes.pill)
            .background(ImmichTheme.colors.onSurface.copy(alpha = ICON_BG_ALPHA))
            .padding(start = 2.dp, top = 2.dp, bottom = 2.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        ImmichAsyncImage(
            url = person.thumbnailUrl,
            contentDescription = person.name,
            fallbackLabel = person.name.take(1),
            modifier = Modifier
                .size(PERSON_AVATAR_DP)
                .clip(ImmichTheme.shapes.pill),
        )
        Text(
            text = person.name,
            style = ImmichTheme.typography.caption,
            color = ImmichTheme.colors.onSurface,
        )
    }
}

@Composable
private fun PrimaryValue(text: String) {
    Text(text = text, style = ImmichTheme.typography.body, color = ImmichTheme.colors.onSurface)
}

@Composable
private fun SecondaryValue(text: String, monospace: Boolean = false) {
    val style = if (monospace) {
        ImmichTheme.typography.caption.copy(fontFamily = FontFamily.Monospace)
    } else {
        ImmichTheme.typography.caption
    }
    Text(text = text, style = style, color = ImmichTheme.colors.muted)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DetailsActions(
    state: PhotoDetailsUiState,
    resumeRequester: FocusRequester,
    onResume: () -> Unit,
    onOpenAlbum: (PhotoDetailAlbum) -> Unit,
    onShowFolder: (String) -> Unit,
    onOpenPerson: (PhotoDetailPerson) -> Unit,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        TvPillButton(
            label = stringResource(R.string.details_resume),
            onClick = onResume,
            emphasized = true,
            leadingIcon = R.drawable.ic_bento_play,
            modifier = Modifier
                .focusRequester(resumeRequester)
                .testTag("details_resume_button"),
        )
        state.albums.firstOrNull()?.let { firstAlbum ->
            TvPillButton(
                label = stringResource(R.string.details_open_album),
                onClick = { onOpenAlbum(firstAlbum) },
                modifier = Modifier.testTag("details_open_album_button"),
            )
        }
        state.folderPath?.takeIf { it.isNotBlank() }?.let { path ->
            TvPillButton(
                label = stringResource(R.string.details_show_folder),
                onClick = { onShowFolder(path) },
                modifier = Modifier.testTag("details_show_folder_button"),
            )
        }
        state.people.firstOrNull()?.let { firstPerson ->
            TvPillButton(
                label = stringResource(R.string.details_more_of_person, firstPerson.name),
                onClick = { onOpenPerson(firstPerson) },
                modifier = Modifier.testTag("details_more_person_button"),
            )
        }
    }
}
