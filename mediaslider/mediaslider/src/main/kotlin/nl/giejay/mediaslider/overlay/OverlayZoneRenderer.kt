package nl.giejay.mediaslider.overlay

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.Space
import android.widget.TextView
import androidx.annotation.VisibleForTesting
import androidx.constraintlayout.widget.ConstraintLayout
import com.zeuskartik.mediaslider.R
import nl.giejay.mediaslider.view.SafeTextClock
import kotlin.math.roundToInt

private const val EDGE_MARGIN_DP = 30
private const val FIELD_VERTICAL_GAP_DP = 4
private const val GLASS_PADDING_H_DP = 14
private const val GLASS_PADDING_V_DP = 8
private const val GLASS_RADIUS_DP = 12f
private const val GLASS_BG_COLOR = 0x99111318.toInt()
private const val GLASS_STROKE_COLOR = 0x33FFFFFF
private const val SHADOW_RADIUS = 6f
private const val MAX_TEXT_LINES = 3
private const val OVERLAY_ELEVATION_DP = 10f
private const val TOP_SCRIM_HEIGHT_DP = 110
private const val BOTTOM_SCRIM_HEIGHT_DP = 160

/** Plain theme-derived styling passed into `mediaslider` without coupling it to Compose theme types. */
data class SliderStyle(
    val primaryTextColor: Int = Color.WHITE,
    val secondaryTextColor: Int = 0xFFE2E8F0.toInt(),
    val accentColor: Int = 0xFFC6F432.toInt(),
    val onAccentColor: Int = 0xFF0B0D10.toInt(),
    val surfaceColor: Int = GLASS_BG_COLOR,
    val borderColor: Int = GLASS_STROKE_COLOR,
)

/** Owns and updates the five zone `LinearLayout` containers inside the slider's plugin layer. */
class OverlayZoneRenderer(private val context: Context) {

    val container: ConstraintLayout = ConstraintLayout(context).apply {
        id = View.generateViewId()
        elevation = context.dpF(OVERLAY_ELEVATION_DP)
    }

    private val bottomScrimView = View(context).apply {
        id = View.generateViewId()
        setBackgroundResource(R.drawable.gradient_overlay)
        visibility = View.GONE
    }

    private val topScrimView = View(context).apply {
        id = View.generateViewId()
        setBackgroundResource(R.drawable.metadata_date_scrim)
        visibility = View.GONE
    }

    private val zoneContainers: Map<OverlayZone, LinearLayout> =
        OverlayZone.entries.associateWith { zone -> createZoneLayout(zone) }

    init {
        attachScrimsAndZones()
    }

    fun setScrimVisible(bottomVisible: Boolean, topVisible: Boolean) {
        bottomScrimView.visibility = if (bottomVisible) View.VISIBLE else View.GONE
        topScrimView.visibility = if (topVisible) View.VISIBLE else View.GONE
    }

    /** Removes per-slide dynamic views while keeping live clocks mounted across transitions. */
    fun clearDynamicText() {
        OverlayZone.entries.forEach { zone ->
            val zoneLayout = zoneContainers.getValue(zone)
            removeDynamicChildren(zoneLayout)
            if (zoneLayout.childCount == 0) {
                // Clockless zones have nothing left to show; clear GLASS background and hide.
                zoneLayout.background = null
                zoneLayout.visibility = View.GONE
            } else {
                // Zones with a surviving clock keep their readability pill and tighten top margins.
                resetVerticalSpacing(zoneLayout)
            }
        }
    }

    /** Removes every view (including live clocks) and hides all zones. */
    fun clearAll() {
        OverlayZone.entries.forEach { zone ->
            val zoneLayout = zoneContainers.getValue(zone)
            zoneLayout.removeAllViews()
            zoneLayout.background = null
            zoneLayout.visibility = View.GONE
        }
    }

    fun renderZone(
        zone: OverlayZone,
        entries: List<ResolvedOverlayEntry>,
        layout: OverlayLayout,
        style: SliderStyle = SliderStyle(),
    ) {
        val zoneLayout = zoneContainers.getValue(zone)
        if (entries.isEmpty()) {
            // Configured fields can still resolve blank for a slide; hide rather than showing an empty pill.
            zoneLayout.removeAllViews()
            zoneLayout.background = null
            zoneLayout.visibility = View.GONE
            return
        }

        applyReadabilityContainer(zoneLayout, layout.readability, style)
        // Strip dynamic TextViews but keep mounted SafeTextClocks in place: removing and recreating
        // TextClock unregisters/re-registers its time-tick broadcast receiver and flickers across slides.
        retainOnlyClocksUpTo(zoneLayout, maxClockCount = entries.count { it is ResolvedOverlayEntry.LiveClock })

        val gravity = horizontalGravityFor(zone)
        entries.forEachIndexed { index, entry ->
            val params = entryLayoutParams(context, gravity, index)
            when (entry) {
                is ResolvedOverlayEntry.LiveClock -> {
                    // Inserting preceding TextViews at 0..index-1 shifts retained SafeTextClocks
                    // rightward so the next surviving clock already sits at `index` without detaching.
                    val existing = zoneLayout.getChildAt(index) as? SafeTextClock
                    if (existing != null) {
                        // Already mounted: restyle in place instead of detaching/re-creating.
                        applyTextStyle(existing, entry, layout, style, gravity)
                        existing.layoutParams = params
                    } else {
                        // First render (or extra clock added): mount a fresh SafeTextClock at `index`.
                        val clock = SafeTextClock(context).also {
                            it.id = R.id.overlay_clock
                            applyTextStyle(it, entry, layout, style, gravity)
                        }
                        zoneLayout.addView(clock, index, params)
                    }
                }
                is ResolvedOverlayEntry.Spacer ->
                    zoneLayout.addView(Space(context), index, spacerLayoutParams(context, entry.field.size))

                // Per-slide resolved metadata is rebuilt each time a slide settles.
                is ResolvedOverlayEntry.TextValue -> {
                    val view = TextView(context).apply {
                        text = entry.text
                        maxLines = MAX_TEXT_LINES
                        ellipsize = TextUtils.TruncateAt.END
                        applyTextStyle(this, entry, layout, style, gravity)
                    }
                    zoneLayout.addView(view, index, params)
                }
            }
        }
        zoneLayout.visibility = View.VISIBLE
    }

    @VisibleForTesting
    fun zoneView(zone: OverlayZone): LinearLayout =
        zoneContainers.getValue(zone)

    private fun applyTextStyle(
        view: TextView,
        entry: ResolvedOverlayEntry,
        layout: OverlayLayout,
        style: SliderStyle,
        gravity: Int,
    ) {
        val scaledSp = entry.field.size.sp * layout.textScale.factor
        view.gravity = gravity
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, scaledSp)
        view.setTextColor(layout.textBrightness.applyTo(entry.field.color.resolve(style.primaryTextColor)))
        view.typeface = if (entry.field.bold) {
            Typeface.create(context.getString(R.string.font_family), Typeface.BOLD)
        } else {
            // The font family is a light one, which is too thin to read on a photo when it is not bold.
            Typeface.SANS_SERIF
        }
        if (layout.hasShadow(entry.field)) {
            view.setShadowLayer(SHADOW_RADIUS, 0f, 0f, Color.BLACK)
        } else {
            view.setShadowLayer(0f, 0f, 0f, Color.TRANSPARENT)
        }
    }

    private fun applyReadabilityContainer(
        zoneLayout: LinearLayout,
        readability: Readability,
        style: SliderStyle,
    ) {
        if (readability == Readability.GLASS) {
            val padH = context.dp(GLASS_PADDING_H_DP)
            val padV = context.dp(GLASS_PADDING_V_DP)
            zoneLayout.setPadding(padH, padV, padH, padV)
            zoneLayout.background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = context.dpF(GLASS_RADIUS_DP)
                setColor(style.surfaceColor)
                setStroke(context.dp(1), GLASS_STROKE_COLOR)
            }
        } else {
            zoneLayout.setPadding(0, 0, 0, 0)
            zoneLayout.background = null
        }
    }

    private fun createZoneLayout(zone: OverlayZone): LinearLayout =
        LinearLayout(context).apply {
            id = View.generateViewId()
            orientation = LinearLayout.VERTICAL
            gravity = horizontalGravityFor(zone)
            visibility = View.GONE
        }

    private fun attachScrimsAndZones() {
        container.addView(
            topScrimView,
            ConstraintLayout.LayoutParams(
                ConstraintLayout.LayoutParams.MATCH_CONSTRAINT,
                context.dp(TOP_SCRIM_HEIGHT_DP),
            ).apply {
                topToTop = ConstraintLayout.LayoutParams.PARENT_ID
                startToStart = ConstraintLayout.LayoutParams.PARENT_ID
                endToEnd = ConstraintLayout.LayoutParams.PARENT_ID
            },
        )
        container.addView(
            bottomScrimView,
            ConstraintLayout.LayoutParams(
                ConstraintLayout.LayoutParams.MATCH_CONSTRAINT,
                context.dp(BOTTOM_SCRIM_HEIGHT_DP),
            ).apply {
                bottomToBottom = ConstraintLayout.LayoutParams.PARENT_ID
                startToStart = ConstraintLayout.LayoutParams.PARENT_ID
                endToEnd = ConstraintLayout.LayoutParams.PARENT_ID
            },
        )
        val margin = context.dp(EDGE_MARGIN_DP)
        zoneContainers.forEach { (zone, view) ->
            container.addView(view, buildZoneConstraints(zone, margin))
        }
    }
}

private fun removeDynamicChildren(zoneLayout: LinearLayout) {
    for (i in zoneLayout.childCount - 1 downTo 0) {
        if (zoneLayout.getChildAt(i) !is SafeTextClock) {
            zoneLayout.removeViewAt(i)
        }
    }
}

// Leaves only existing SafeTextClock children (up to maxClockCount) so renderZone can insert
// per-slide TextViews around them without detaching live clocks.
private fun retainOnlyClocksUpTo(zoneLayout: LinearLayout, maxClockCount: Int) {
    removeDynamicChildren(zoneLayout)
    while (zoneLayout.childCount > maxClockCount) {
        zoneLayout.removeViewAt(zoneLayout.childCount - 1)
    }
}

// When dynamic fields above a clock (e.g. [DATE, CLOCK]) are cleared on transition start, zero out
// the surviving clock's topMargin so the zone container does not keep an empty top gap.
private fun resetVerticalSpacing(zoneLayout: LinearLayout) {
    val gapPx = zoneLayout.context.dp(FIELD_VERTICAL_GAP_DP)
    for (i in 0 until zoneLayout.childCount) {
        val child = zoneLayout.getChildAt(i)
        val params = child.layoutParams as? LinearLayout.LayoutParams ?: continue
        val targetTopMargin = if (i > 0) gapPx else 0
        if (params.topMargin != targetTopMargin) {
            params.topMargin = targetTopMargin
            child.layoutParams = params
        }
    }
}

private fun entryLayoutParams(context: Context, gravity: Int, index: Int): LinearLayout.LayoutParams =
    LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.WRAP_CONTENT,
        LinearLayout.LayoutParams.WRAP_CONTENT,
    ).apply {
        this.gravity = gravity
        if (index > 0) {
            topMargin = context.dp(FIELD_VERTICAL_GAP_DP)
        }
    }

// Without a gap of its own, so a spacer adds exactly its height to the gap between two fields.
private fun spacerLayoutParams(context: Context, size: FieldSize): LinearLayout.LayoutParams =
    LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, context.dp(size.spacerDp))

private fun buildZoneConstraints(zone: OverlayZone, margin: Int): ConstraintLayout.LayoutParams =
    ConstraintLayout.LayoutParams(
        ConstraintLayout.LayoutParams.WRAP_CONTENT,
        ConstraintLayout.LayoutParams.WRAP_CONTENT,
    ).apply {
        setMargins(margin, margin, margin, margin)
        when (zone) {
            OverlayZone.TOP_LEFT -> {
                topToTop = ConstraintLayout.LayoutParams.PARENT_ID
                startToStart = ConstraintLayout.LayoutParams.PARENT_ID
            }
            OverlayZone.TOP_RIGHT -> {
                topToTop = ConstraintLayout.LayoutParams.PARENT_ID
                endToEnd = ConstraintLayout.LayoutParams.PARENT_ID
            }
            OverlayZone.BOTTOM_LEFT -> {
                bottomToBottom = ConstraintLayout.LayoutParams.PARENT_ID
                startToStart = ConstraintLayout.LayoutParams.PARENT_ID
            }
            OverlayZone.BOTTOM_CENTER -> {
                bottomToBottom = ConstraintLayout.LayoutParams.PARENT_ID
                startToStart = ConstraintLayout.LayoutParams.PARENT_ID
                endToEnd = ConstraintLayout.LayoutParams.PARENT_ID
            }
            OverlayZone.BOTTOM_RIGHT -> {
                bottomToBottom = ConstraintLayout.LayoutParams.PARENT_ID
                endToEnd = ConstraintLayout.LayoutParams.PARENT_ID
            }
        }
    }

private fun horizontalGravityFor(zone: OverlayZone): Int = when (zone) {
    OverlayZone.TOP_LEFT, OverlayZone.BOTTOM_LEFT -> Gravity.START
    OverlayZone.BOTTOM_CENTER -> Gravity.CENTER_HORIZONTAL
    OverlayZone.TOP_RIGHT, OverlayZone.BOTTOM_RIGHT -> Gravity.END
}

private fun Context.dp(value: Int): Int =
    TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        value.toFloat(),
        resources.displayMetrics,
    ).roundToInt()

private fun Context.dpF(value: Float): Float =
    TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        value,
        resources.displayMetrics,
    )
