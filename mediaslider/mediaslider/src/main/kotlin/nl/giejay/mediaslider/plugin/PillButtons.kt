package nl.giejay.mediaslider.plugin

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.util.TypedValue
import android.view.Gravity
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.DrawableRes
import androidx.annotation.IdRes
import androidx.annotation.StringRes
import androidx.core.graphics.ColorUtils
import nl.giejay.mediaslider.overlay.SliderStyle
import kotlin.math.roundToInt

internal const val LABEL_GAP_DP = 5
internal const val BUTTON_PAD_H_DP = 11
internal const val BUTTON_SIZE_DP = 32
private const val FULL_PILL_RADIUS_DP = 999f
private const val ICON_SIZE_DP = 13
private const val LABEL_TEXT_SP = 10f
private const val FOCUS_STROKE_DP = 2
private const val FOCUSED_FILL_ALPHA = 48
private const val ACTIVE_FILL_ALPHA = 40
private const val FOCUSED_SCALE = 1.06f
private const val IDLE_SCALE = 1.0f

internal data class PillButtonSpec(
    @IdRes val viewId: Int,
    @DrawableRes val iconRes: Int,
    val tag: String,
    @StringRes val contentDescriptionRes: Int,
)

/** A focusable button of the controls bar; [label] is null when it only shows an icon. */
internal class PillButton(val view: LinearLayout, val icon: ImageView, val label: TextView? = null)

/** Builds the buttons of the controls bar; [onInteraction] runs whenever one of them gets the focus. */
internal class PillButtonFactory(
    private val context: Context,
    private val style: SliderStyle,
    private val onInteraction: () -> Unit,
) {
    fun iconButton(spec: PillButtonSpec): PillButton {
        val icon = iconView(spec.iconRes)
        val view = basePillButton(spec).apply { addView(icon) }
        view.layoutParams = context.dp(BUTTON_SIZE_DP).let { LinearLayout.LayoutParams(it, it) }
        return PillButton(view, icon)
    }

    fun labeledButton(spec: PillButtonSpec, @StringRes labelRes: Int = spec.contentDescriptionRes): PillButton {
        val icon = iconView(spec.iconRes)
        val label = barText(context, style, context.getString(labelRes)).apply { maxLines = 1 }
        val view = basePillButton(spec).apply {
            val padH = context.dp(BUTTON_PAD_H_DP)
            setPadding(padH, 0, padH, 0)
            addView(icon)
            addView(label, wrapContent().apply { marginStart = context.dp(LABEL_GAP_DP) })
        }
        view.layoutParams = wrapContent().apply { height = context.dp(BUTTON_SIZE_DP) }
        return PillButton(view, icon, label)
    }

    private fun basePillButton(spec: PillButtonSpec): LinearLayout = LinearLayout(context).apply {
        id = spec.viewId
        tag = spec.tag
        contentDescription = context.getString(spec.contentDescriptionRes)
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER
        isFocusable = true
        isClickable = true
        background = pillDrawable(context, style)
        setOnFocusChangeListener { view, hasFocus ->
            val scale = if (hasFocus) FOCUSED_SCALE else IDLE_SCALE
            view.scaleX = scale
            view.scaleY = scale
            if (hasFocus) onInteraction()
        }
    }

    private fun iconView(@DrawableRes iconRes: Int): ImageView = ImageView(context).apply {
        layoutParams = context.dp(ICON_SIZE_DP).let { LinearLayout.LayoutParams(it, it) }
        setImageResource(iconRes)
        imageTintList = ColorStateList.valueOf(style.primaryTextColor)
        scaleType = ImageView.ScaleType.FIT_CENTER
    }
}

internal fun barText(context: Context, style: SliderStyle, value: String): TextView = TextView(context).apply {
    text = value
    setTextColor(style.primaryTextColor)
    setTextSize(TypedValue.COMPLEX_UNIT_SP, LABEL_TEXT_SP)
    includeFontPadding = false
}

/** Background of an ordinary button: outlined in the accent colour when focused, lit when [highlighted]. */
internal fun pillDrawable(context: Context, style: SliderStyle, highlighted: Boolean = false): StateListDrawable {
    val idleFill = if (highlighted) {
        ColorUtils.setAlphaComponent(style.primaryTextColor, ACTIVE_FILL_ALPHA)
    } else {
        Color.TRANSPARENT
    }
    return focusable(
        focused = roundedFill(context, ColorUtils.setAlphaComponent(style.primaryTextColor, FOCUSED_FILL_ALPHA))
            .apply { setStroke(context.dp(FOCUS_STROKE_DP), style.accentColor) },
        idle = roundedFill(context, idleFill),
    )
}

/** Background filled with the accent colour, for something that is running. */
internal fun accentPillDrawable(context: Context, style: SliderStyle): StateListDrawable = focusable(
    focused = roundedFill(context, style.accentColor)
        .apply { setStroke(context.dp(FOCUS_STROKE_DP), style.primaryTextColor) },
    idle = roundedFill(context, style.accentColor),
)

internal fun roundedFill(context: Context, color: Int): GradientDrawable = GradientDrawable().apply {
    cornerRadius = FULL_PILL_RADIUS_DP * context.resources.displayMetrics.density
    setColor(color)
}

private fun focusable(focused: GradientDrawable, idle: GradientDrawable) = StateListDrawable().apply {
    addState(intArrayOf(android.R.attr.state_focused), focused)
    addState(intArrayOf(), idle)
}

internal fun wrapContent() = LinearLayout.LayoutParams(
    LinearLayout.LayoutParams.WRAP_CONTENT,
    LinearLayout.LayoutParams.WRAP_CONTENT,
)

internal fun Context.dp(dp: Int): Int = (dp * resources.displayMetrics.density).roundToInt()
