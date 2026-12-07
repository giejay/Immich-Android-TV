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

    fun clearDynamicText() {
        OverlayZone.entries.forEach { zone ->
            zoneContainers.getValue(zone).removeAllViews()
            zoneContainers.getValue(zone).background = null
            zoneContainers.getValue(zone).visibility = View.GONE
        }
    }

    fun renderZone(
        zone: OverlayZone,
        entries: List<ResolvedOverlayEntry>,
        layout: OverlayLayout,
        style: SliderStyle = SliderStyle(),
    ) {
        val zoneLayout = zoneContainers.getValue(zone)
        zoneLayout.removeAllViews()
        if (entries.isEmpty()) {
            zoneLayout.background = null
            zoneLayout.visibility = View.GONE
            return
        }

        applyReadabilityContainer(zoneLayout, layout.readability, style)
        val gravity = horizontalGravityFor(zone)
        entries.forEachIndexed { index, entry ->
            val view = createEntryView(entry, layout, style, gravity)
            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply {
                this.gravity = gravity
                if (index > 0) {
                    topMargin = context.dp(FIELD_VERTICAL_GAP_DP)
                }
            }
            zoneLayout.addView(view, params)
        }
        zoneLayout.visibility = View.VISIBLE
    }

    @VisibleForTesting
    fun zoneView(zone: OverlayZone): LinearLayout =
        zoneContainers.getValue(zone)

    private fun createEntryView(
        entry: ResolvedOverlayEntry,
        layout: OverlayLayout,
        style: SliderStyle,
        gravity: Int,
    ): TextView {
        val scaledSp = entry.field.size.sp * layout.textScale.factor
        val view: TextView = when (entry) {
            is ResolvedOverlayEntry.LiveClock -> SafeTextClock(context)
            is ResolvedOverlayEntry.TextValue -> TextView(context).apply {
                text = entry.text
                maxLines = MAX_TEXT_LINES
                ellipsize = TextUtils.TruncateAt.END
            }
        }
        return view.apply {
            this.gravity = gravity
            setTextSize(TypedValue.COMPLEX_UNIT_SP, scaledSp)
            setTextColor(style.primaryTextColor)
            typeface = Typeface.create(context.getString(R.string.font_family), Typeface.BOLD)
            if (layout.readability == Readability.SHADOW) {
                setShadowLayer(SHADOW_RADIUS, 0f, 0f, Color.BLACK)
            } else {
                setShadowLayer(0f, 0f, 0f, Color.TRANSPARENT)
            }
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
