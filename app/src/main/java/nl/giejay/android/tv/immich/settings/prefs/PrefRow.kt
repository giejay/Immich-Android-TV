package nl.giejay.android.tv.immich.settings.prefs

import androidx.annotation.ArrayRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import nl.giejay.android.tv.immich.shared.prefs.PrefScreen

/** One titled group of rows in a rendered [PrefScreen]. [titleRes] is 0 for an untitled group. */
@Immutable
data class PrefSection(
    @StringRes val titleRes: Int,
    val rows: List<PrefRow>,
)

/**
 * What the Compose settings renderer shows for one pref. Plain data, no Android types, so the
 * mapping from the sealed `Pref` hierarchy is unit-testable. [key] is the pref's stable key.
 */
@Immutable
sealed interface PrefRow {
    val key: String

    @get:StringRes
    val titleRes: Int

    @get:StringRes
    val summaryRes: Int

    data class Toggle(
        override val key: String,
        override val titleRes: Int,
        override val summaryRes: Int,
        val checked: Boolean,
    ) : PrefRow

    /** A single choice; [selectedValue] is the stored string form of the current value. */
    data class Choice(
        override val key: String,
        override val titleRes: Int,
        override val summaryRes: Int,
        val options: ChoiceOptions,
        val selectedValue: String,
        val expanded: Boolean,
    ) : PrefRow

    data class Stepper(
        override val key: String,
        override val titleRes: Int,
        override val summaryRes: Int,
        val value: Int,
        val min: Int,
        val max: Int,
        val step: Int,
    ) : PrefRow

    /** Opens [target] inside the settings pane. */
    data class Link(
        override val key: String,
        override val titleRes: Int,
        override val summaryRes: Int,
        val target: PrefScreen,
    ) : PrefRow

    /** Runs the pref's own click action. [value], when not blank, is shown instead of the summary. */
    data class Action(
        override val key: String,
        override val titleRes: Int,
        override val summaryRes: Int,
        val value: String,
    ) : PrefRow

    /** Opens a picker screen (albums, people) that fills a string set. */
    data class Selection(
        override val key: String,
        override val titleRes: Int,
        override val summaryRes: Int,
        val selectedCount: Int,
    ) : PrefRow
}

@Immutable
sealed interface ChoiceOptions {
    /** Labels and stored values from two parallel string arrays. */
    data class FromArrays(@ArrayRes val titlesRes: Int, @ArrayRes val valuesRes: Int) : ChoiceOptions

    data class Labeled(val options: List<ChoiceOption>) : ChoiceOptions
}

@Immutable
data class ChoiceOption(val value: String, @StringRes val labelRes: Int)
