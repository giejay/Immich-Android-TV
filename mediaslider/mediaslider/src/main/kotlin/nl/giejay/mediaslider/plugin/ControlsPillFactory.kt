package nl.giejay.mediaslider.plugin

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import androidx.core.graphics.ColorUtils
import com.zeuskartik.mediaslider.R
import nl.giejay.mediaslider.overlay.SliderStyle

private const val BAR_PADDING_DP = 4
private const val BAR_ITEM_GAP_DP = 3
private const val DIVIDER_WIDTH_DP = 1
private const val DIVIDER_HEIGHT_DP = 15
private const val DIVIDER_MARGIN_H_DP = 4
private const val BAR_BORDER_DP = 1
private const val GLASS_ALPHA = 204
private const val TRACK_ALPHA = 36
private const val DIVIDER_COLOR = 0x33FFFFFF
private const val DEFAULT_SEEK_MAX = 100

private val PREVIOUS = PillButtonSpec(
    R.id.slider_ctrl_prev, R.drawable.ic_slider_prev, "slider_ctrl_prev", R.string.image_controller_previous,
)
private val NEXT = PillButtonSpec(
    R.id.slider_ctrl_next, R.drawable.ic_slider_next, "slider_ctrl_next", R.string.image_controller_next,
)
private val PLAY_PAUSE = PillButtonSpec(
    R.id.slider_ctrl_play_pause, R.drawable.ic_slider_play, "slider_ctrl_play_pause", R.string.media_play,
)
private val MUTE = PillButtonSpec(
    R.id.slider_ctrl_mute, R.drawable.ic_slider_unmute, "slider_ctrl_mute", R.string.media_mute,
)
private val EXTERNAL = PillButtonSpec(
    R.id.slider_ctrl_external, R.drawable.ic_open_external, "slider_ctrl_external", R.string.open_in_external_player,
)
private val INTERVAL = PillButtonSpec(
    R.id.slider_ctrl_interval, R.drawable.ic_slider_clock, "slider_ctrl_interval", R.string.slider_controls_interval,
)
private val SHUFFLE = PillButtonSpec(
    R.id.slider_ctrl_shuffle, R.drawable.ic_slider_shuffle, "slider_ctrl_shuffle", R.string.slider_controls_shuffle,
)
private val DETAILS = PillButtonSpec(
    R.id.slider_ctrl_details, R.drawable.ic_slider_details, "slider_ctrl_details", R.string.slider_controls_details,
)
private val FAVORITE = PillButtonSpec(
    R.id.slider_ctrl_favorite, R.drawable.ic_favorite_border, "slider_ctrl_favorite", R.string.favorite,
)
private val OVERLAY = PillButtonSpec(
    R.id.slider_ctrl_overlay, R.drawable.ic_slider_overlay, "slider_ctrl_overlay", R.string.slider_controls_overlay,
)

internal class ControlsBarViews(
    val rootContainer: LinearLayout,
    val videoProgressRow: LinearLayout,
    val seekBar: SeekBar,
    val positionText: TextView,
    val durationText: TextView,
    val glassPillBar: LinearLayout,
    val previousButton: LinearLayout,
    val nextButton: LinearLayout,
    val slideshowGroup: SlideshowGroup,
    val playPauseButton: LinearLayout,
    val playPauseIcon: ImageView,
    val muteButton: LinearLayout,
    val muteIcon: ImageView,
    val externalPlayerButton: LinearLayout,
    val videoDivider: View,
    val intervalButton: LinearLayout,
    val intervalLabel: TextView,
    val shuffleButton: LinearLayout,
    val detailsButton: LinearLayout,
    val favoriteButton: LinearLayout,
    val favoriteIcon: ImageView,
    val overlayButton: LinearLayout,
    val progressTrack: FrameLayout,
    val progressFill: View,
)

/** Programmatically constructs Bento-styled glass controls and progress views without Compose dependencies. */
internal object ControlsPillFactory {

    fun build(
        context: Context,
        style: SliderStyle,
        onInteraction: () -> Unit,
    ): ControlsBarViews {
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            visibility = View.GONE
            clipChildren = false
            clipToPadding = false
        }
        val seekRow = buildVideoSeekRow(context, style, onInteraction)
        root.addView(seekRow.row)

        val pillBar = buildPillBar(context, style)
        root.addView(pillBar)
        val fill = View(context)
        val track = FrameLayout(context).apply {
            visibility = View.GONE
            addView(fill, FrameLayout.LayoutParams(0, FrameLayout.LayoutParams.MATCH_PARENT))
        }

        val buttons = PillButtonFactory(context, style, onInteraction)
        val previous = pillBar.addButton(buttons.iconButton(PREVIOUS))
        val next = pillBar.addButton(buttons.iconButton(NEXT))
        addDivider(context, pillBar)
        val slideshowGroup = SlideshowGroup(context, style, buttons)
        pillBar.addView(slideshowGroup.root)
        addDivider(context, pillBar)
        val playPause = pillBar.addButton(buttons.labeledButton(PLAY_PAUSE, R.string.slider_controls_video))
        val mute = pillBar.addButton(buttons.iconButton(MUTE))
        val external = pillBar.addButton(buttons.iconButton(EXTERNAL))
        val videoDivider = addDivider(context, pillBar)
        val interval = pillBar.addButton(buttons.labeledButton(INTERVAL))
        val shuffle = pillBar.addButton(buttons.labeledButton(SHUFFLE))
        val details = pillBar.addButton(buttons.labeledButton(DETAILS))
        val favorite = pillBar.addButton(buttons.iconButton(FAVORITE))
        val overlay = pillBar.addButton(buttons.labeledButton(OVERLAY))

        return ControlsBarViews(
            rootContainer = root,
            videoProgressRow = seekRow.row,
            seekBar = seekRow.seekBar,
            positionText = seekRow.positionText,
            durationText = seekRow.durationText,
            glassPillBar = pillBar,
            previousButton = previous.view,
            nextButton = next.view,
            slideshowGroup = slideshowGroup,
            playPauseButton = playPause.view,
            playPauseIcon = playPause.icon,
            muteButton = mute.view,
            muteIcon = mute.icon,
            externalPlayerButton = external.view,
            videoDivider = videoDivider,
            intervalButton = interval.view,
            intervalLabel = checkNotNull(interval.label),
            shuffleButton = shuffle.view,
            detailsButton = details.view,
            favoriteButton = favorite.view,
            favoriteIcon = favorite.icon,
            overlayButton = overlay.view,
            progressTrack = track,
            progressFill = fill,
        )
    }

    private fun buildPillBar(context: Context, style: SliderStyle) = LinearLayout(context).apply {
        id = R.id.slideshow_controls_bar
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        tag = "slideshow_controls_bar"
        val padPx = context.dp(BAR_PADDING_DP)
        setPadding(padPx, padPx, padPx, padPx)
        background = glassBackground(context, style)
        clipChildren = false
        clipToPadding = false
    }

    private fun LinearLayout.addButton(button: PillButton): PillButton {
        (button.view.layoutParams as LinearLayout.LayoutParams).marginEnd = context.dp(BAR_ITEM_GAP_DP)
        addView(button.view)
        return button
    }

    fun applyStyle(views: ControlsBarViews, style: SliderStyle, isShuffleActive: Boolean, isFavorite: Boolean) {
        views.glassPillBar.background = glassBackground(views.glassPillBar.context, style)
        views.progressTrack.setBackgroundColor(ColorUtils.setAlphaComponent(style.primaryTextColor, TRACK_ALPHA))
        views.progressFill.setBackgroundColor(style.accentColor)

        listOf(
            views.previousButton,
            views.nextButton,
            views.playPauseButton,
            views.muteButton,
            views.externalPlayerButton,
            views.intervalButton,
            views.detailsButton,
            views.overlayButton,
        ).forEach { it.background = pillDrawable(it.context, style) }

        views.shuffleButton.background = pillDrawable(views.shuffleButton.context, style, isShuffleActive)
        views.favoriteButton.background = pillDrawable(views.favoriteButton.context, style, isFavorite)
        views.favoriteIcon.imageTintList = ColorStateList.valueOf(
            if (isFavorite) style.accentColor else style.primaryTextColor,
        )
        views.seekBar.progressTintList = ColorStateList.valueOf(style.accentColor)
        views.seekBar.thumbTintList = ColorStateList.valueOf(style.accentColor)
    }

    private fun buildVideoSeekRow(
        context: Context,
        style: SliderStyle,
        onInteraction: () -> Unit,
    ): SeekRowTuple {
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            visibility = View.GONE
            background = glassBackground(context, style)
            val padH = context.dp(BUTTON_PAD_H_DP)
            val padV = context.dp(BAR_PADDING_DP)
            setPadding(padH, padV, padH, padV)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { bottomMargin = context.dp(LABEL_GAP_DP) }
        }
        val posText = barText(context, style, "0:00")
        val durText = barText(context, style, "0:00")
        val seekBar = SeekBar(context).apply {
            id = R.id.slider_ctrl_seekbar
            max = DEFAULT_SEEK_MAX
            isFocusable = true
            isFocusableInTouchMode = false
            progressTintList = ColorStateList.valueOf(style.accentColor)
            thumbTintList = ColorStateList.valueOf(style.accentColor)
            setOnFocusChangeListener { _, hasFocus -> if (hasFocus) onInteraction() }
        }
        row.addView(posText)
        row.addView(
            seekBar,
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = context.dp(LABEL_GAP_DP)
                marginEnd = context.dp(LABEL_GAP_DP)
            },
        )
        row.addView(durText)
        return SeekRowTuple(row, seekBar, posText, durText)
    }

    private fun addDivider(context: Context, parent: LinearLayout): View {
        val divider = View(context).apply { setBackgroundColor(DIVIDER_COLOR) }
        val params = LinearLayout.LayoutParams(context.dp(DIVIDER_WIDTH_DP), context.dp(DIVIDER_HEIGHT_DP)).apply {
            marginStart = context.dp(DIVIDER_MARGIN_H_DP)
            marginEnd = context.dp(DIVIDER_MARGIN_H_DP)
        }
        parent.addView(divider, params)
        return divider
    }

    private fun glassBackground(context: Context, style: SliderStyle): GradientDrawable =
        roundedFill(context, ColorUtils.setAlphaComponent(style.surfaceColor, GLASS_ALPHA))
            .apply { setStroke(context.dp(BAR_BORDER_DP), style.borderColor) }

    private data class SeekRowTuple(
        val row: LinearLayout,
        val seekBar: SeekBar,
        val positionText: TextView,
        val durationText: TextView,
    )
}
