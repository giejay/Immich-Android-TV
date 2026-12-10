package nl.giejay.android.tv.immich.settings.prefs

import nl.giejay.android.tv.immich.shared.prefs.ActionPref
import nl.giejay.android.tv.immich.shared.prefs.AppPreferences
import nl.giejay.android.tv.immich.shared.prefs.BooleanPref
import nl.giejay.android.tv.immich.shared.prefs.EnumByTitlePref
import nl.giejay.android.tv.immich.shared.prefs.EnumPref
import nl.giejay.android.tv.immich.shared.prefs.EnumWithTitle
import nl.giejay.android.tv.immich.shared.prefs.IntListPref
import nl.giejay.android.tv.immich.shared.prefs.IntSeekbarPref
import nl.giejay.android.tv.immich.shared.prefs.JsonPref
import nl.giejay.android.tv.immich.shared.prefs.NotUserEditableStringPref
import nl.giejay.android.tv.immich.shared.prefs.Pref
import nl.giejay.android.tv.immich.shared.prefs.PrefScreen
import nl.giejay.android.tv.immich.shared.prefs.ScreenLinkPref
import nl.giejay.android.tv.immich.shared.prefs.StringPref
import nl.giejay.android.tv.immich.shared.prefs.StringSetPref

private const val SEEKBAR_MIN = 0
private const val SEEKBAR_MAX = 100
private const val SEEKBAR_STEP = 5

/** Turns a [PrefScreen] tree into rows with their current values. */
fun PrefScreen.toSections(
    preferences: AppPreferences,
    expandedKey: String? = null,
): List<PrefSection> = children.map { category ->
    PrefSection(
        titleRes = category.titleRes,
        rows = category.children.mapNotNull { pref -> pref.toRow(preferences, expandedKey) },
    )
}.filter { it.rows.isNotEmpty() }

/** The stored string form of [pref]'s current value, as used by choice options. */
@Suppress("UNCHECKED_CAST")
fun storedValueOf(pref: Pref<*, *, *>, preferences: AppPreferences): String {
    val typed = pref as Pref<Any?, *, String>
    return typed.toPrefValue(preferences.get(typed))
}

/** Saves [stored], the string form of a choice option, through the pref's own parser. */
@Suppress("UNCHECKED_CAST")
fun saveStoredValue(pref: Pref<*, *, *>, stored: String, preferences: AppPreferences) {
    val typed = pref as Pref<Any?, *, String>
    preferences.save(typed, typed.fromPrefValue(stored))
}

private fun Pref<*, *, *>.toRow(preferences: AppPreferences, expandedKey: String?): PrefRow? {
    val key = key()
    return when (this) {
        is BooleanPref -> PrefRow.Toggle(key, titleRes, summaryRes, preferences.get(this))
        is EnumPref<*> -> choice(preferences, expandedKey, ChoiceOptions.FromArrays(titlesResourceId, valuesResourceId))
        is IntListPref -> choice(preferences, expandedKey, ChoiceOptions.FromArrays(titlesResourceId, valuesResourceId))
        is EnumByTitlePref<*> -> choice(
            preferences,
            expandedKey,
            ChoiceOptions.Labeled(
                getEnumEntries().map { entry ->
                    // A star-projected EnumByTitlePref only exposes the first bound (Enum).
                    ChoiceOption(entry.toString(), (entry as EnumWithTitle).titleRes)
                },
            ),
        )
        is IntSeekbarPref -> PrefRow.Stepper(
            key, titleRes, summaryRes, preferences.get(this), SEEKBAR_MIN, SEEKBAR_MAX, SEEKBAR_STEP,
        )
        is ScreenLinkPref -> PrefRow.Link(key, titleRes, summaryRes, target())
        is ActionPref -> PrefRow.Action(key, titleRes, summaryRes, preferences.get(this))
        is StringSetPref -> PrefRow.Selection(key, titleRes, summaryRes, preferences.get(this).size)
        // Not edited in the settings hub: server credentials live in the sign-in flow, JSON prefs in
        // their own editors (overlay, home layout).
        is StringPref, is NotUserEditableStringPref, is JsonPref<*> -> null
    }
}

private fun Pref<*, *, *>.choice(
    preferences: AppPreferences,
    expandedKey: String?,
    options: ChoiceOptions,
): PrefRow.Choice = PrefRow.Choice(
    key = key(),
    titleRes = titleRes,
    summaryRes = summaryRes,
    options = options,
    selectedValue = storedValueOf(this, preferences),
    expanded = key() == expandedKey,
)
