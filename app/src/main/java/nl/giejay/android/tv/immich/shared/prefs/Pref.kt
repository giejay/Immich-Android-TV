package nl.giejay.android.tv.immich.shared.prefs

import android.content.Context
import android.content.SharedPreferences
import androidx.annotation.ArrayRes
import androidx.annotation.StringRes
import androidx.navigation.NavController
import androidx.preference.CheckBoxPreference
import androidx.preference.EditTextPreference
import androidx.preference.ListPreference
import androidx.preference.Preference
import androidx.preference.PreferenceManager
import androidx.preference.SeekBarPreference
import nl.giejay.android.tv.immich.album.AlbumFragmentDirections

sealed class PrefScreen(
    @StringRes val titleRes: Int,
    val key: String,
    val children: List<PrefCategory>,
    val onViewCreated: (PreferenceManager) -> Unit = {},
) {
    open fun resolveTitle(context: Context): String =
        if (titleRes != 0) context.getString(titleRes) else ""

    fun findByKey(key: String): Pref<*, *, *>? =
        children.firstNotNullOfOrNull { it.findByKey(key) }
}

data class PrefCategory(
    @StringRes val titleRes: Int = 0,
    val children: List<Pref<*, *, *>>,
) {
    fun resolveTitle(context: Context): String =
        if (titleRes != 0) context.getString(titleRes) else ""

    fun findByKey(key: String): Pref<*, *, *>? =
        children.find { it.key() == key }
}

sealed class Pref<T, PREF : Preference, PREFTYPE>(
    val defaultValue: T,
    @StringRes val titleRes: Int = 0,
    @StringRes val summaryRes: Int = 0,
) {
    abstract fun getValue(sharedPreferences: SharedPreferences): T

    open fun key(): String = javaClass.simpleName.lowercase()

    abstract fun save(sharedPreferences: SharedPreferences, value: T)

    @Suppress("UNCHECKED_CAST")
    open fun fromPrefValue(prefValue: PREFTYPE): T {
        // Stored pref value and the Pref type match by default, except e.g. IntListPref (stored as String).
        return prefValue as T
    }

    open fun onClick(context: Context, controller: NavController): Boolean = false

    @Suppress("UNCHECKED_CAST")
    open fun toPrefValue(value: T): PREFTYPE = value as PREFTYPE

    open fun resolveTitle(context: Context): String =
        if (titleRes != 0) context.getString(titleRes) else ""

    open fun resolveSummary(context: Context): String =
        if (summaryRes != 0) context.getString(summaryRes) else ""

    open fun createPreference(context: Context): PREF {
        val createPref = createPref(context)
        createPref.key = key()
        createPref.title = resolveTitle(context)
        createPref.setDefaultValue(toPrefValue(defaultValue))
        createPref.summary = resolveSummary(context)
        return createPref
    }

    abstract fun createPref(context: Context): PREF
}

sealed class NotUserEditableStringPref(
    @StringRes titleRes: Int,
    @StringRes summaryRes: Int,
) : Pref<String, Preference, String>("", titleRes, summaryRes) {
    override fun save(sharedPreferences: SharedPreferences, value: String) {
        sharedPreferences.edit().putString(key(), value).apply()
    }

    override fun createPref(context: Context): Preference = Preference(context)

    override fun getValue(sharedPreferences: SharedPreferences): String = ""
}

open class ActionPref(
    val keyOverride: String? = null,
    @StringRes titleRes: Int,
    @StringRes summaryRes: Int,
    val onClick: (Context, NavController) -> Boolean,
) : Pref<String, Preference, String>("", titleRes, summaryRes) {
    override fun key(): String = keyOverride ?: super.key()

    override fun save(sharedPreferences: SharedPreferences, value: String) {
        // Action items do not persist state unless overridden (e.g. USER_ID).
    }

    override fun getValue(sharedPreferences: SharedPreferences): String = ""

    override fun onClick(context: Context, controller: NavController): Boolean =
        onClick.invoke(context, controller)

    override fun createPref(context: Context): Preference =
        Preference(context).apply { key = key() }
}

/**
 * Opens another [PrefScreen]. The Compose settings hub renders [target] in place as a drill-down;
 * Leanback settings dialogs (album and asset-grid settings) navigate to a dialog for it instead.
 * [key] must equal the target screen's key: the dialog looks the screen up by it.
 */
class ScreenLinkPref(
    key: String,
    @StringRes titleRes: Int,
    @StringRes summaryRes: Int,
    val target: () -> PrefScreen,
) : ActionPref(
    keyOverride = key,
    titleRes = titleRes,
    summaryRes = summaryRes,
    onClick = { _, navController ->
        navController.navigate(AlbumFragmentDirections.actionGlobalToSettingsDialog(key))
        true
    },
)

sealed class EnumPref<T>(
    defaultValue: T,
    @StringRes titleRes: Int,
    @StringRes summaryRes: Int,
    @ArrayRes val titlesResourceId: Int,
    @ArrayRes val valuesResourceId: Int,
) : Pref<T, ListPreference, String>(defaultValue, titleRes, summaryRes) where T : Enum<T> {
    override fun save(sharedPreferences: SharedPreferences, value: T) {
        sharedPreferences.edit().putString(key(), value.toString()).apply()
    }

    override fun toPrefValue(value: T): String = value.toString()

    override fun getValue(sharedPreferences: SharedPreferences): T =
        fromPrefValue(sharedPreferences.getString(key(), toPrefValue(defaultValue))!!)

    abstract override fun fromPrefValue(prefValue: String): T

    override fun createPref(context: Context): ListPreference =
        ListPreference(context).apply {
            setEntries(titlesResourceId)
            dialogTitle = resolveSummary(context)
            setEntryValues(valuesResourceId)
        }
}

sealed class EnumByTitlePref<T>(
    defaultValue: T,
    @StringRes titleRes: Int,
    @StringRes summaryRes: Int,
) : Pref<T, ListPreference, String>(defaultValue, titleRes, summaryRes) where T : Enum<T>, T : EnumWithTitle {
    override fun save(sharedPreferences: SharedPreferences, value: T) {
        sharedPreferences.edit().putString(key(), value.toString()).apply()
    }

    override fun toPrefValue(value: T): String = value.toString()

    abstract override fun fromPrefValue(prefValue: String): T

    override fun getValue(sharedPreferences: SharedPreferences): T =
        fromPrefValue(sharedPreferences.getString(key(), toPrefValue(defaultValue))!!)

    abstract fun getEnumEntries(): Array<T>

    override fun createPref(context: Context): ListPreference =
        ListPreference(context).apply {
            val enumEntries = getEnumEntries()
            entries = enumEntries.map { it.getTitle(context) }.toTypedArray()
            dialogTitle = resolveSummary(context)
            entryValues = enumEntries.map { it.toString() }.toTypedArray()
        }
}

sealed class BooleanPref(
    defaultValue: Boolean,
    @StringRes titleRes: Int,
    @StringRes summaryRes: Int,
) : Pref<Boolean, CheckBoxPreference, Boolean>(defaultValue, titleRes, summaryRes) {
    override fun save(sharedPreferences: SharedPreferences, value: Boolean) {
        sharedPreferences.edit().putBoolean(key(), value).apply()
    }

    override fun createPref(context: Context): CheckBoxPreference = CheckBoxPreference(context)

    override fun getValue(sharedPreferences: SharedPreferences): Boolean =
        sharedPreferences.getBoolean(key(), defaultValue)
}

sealed class StringPref(
    defaultValue: String,
    @StringRes titleRes: Int,
    @StringRes summaryRes: Int,
) : Pref<String, EditTextPreference, String>(defaultValue, titleRes, summaryRes) {
    override fun save(sharedPreferences: SharedPreferences, value: String) {
        sharedPreferences.edit().putString(key(), value).apply()
    }

    override fun createPref(context: Context): EditTextPreference = EditTextPreference(context)

    override fun getValue(sharedPreferences: SharedPreferences): String =
        sharedPreferences.getString(key(), defaultValue) ?: defaultValue
}

sealed class StringSetPref(
    defaultValue: Set<String>,
    @StringRes titleRes: Int = 0,
    @StringRes summaryRes: Int = 0,
) : Pref<Set<String>, Preference, Set<String>>(defaultValue, titleRes, summaryRes) {
    override fun save(sharedPreferences: SharedPreferences, value: Set<String>) {
        sharedPreferences.edit().putStringSet(key(), value.toSet()).apply()
    }

    override fun createPref(context: Context): Preference = Preference(context)

    override fun getValue(sharedPreferences: SharedPreferences): Set<String> =
        sharedPreferences.getStringSet(key(), defaultValue)?.toSet() ?: defaultValue
}

sealed class IntSeekbarPref(
    defaultValue: Int,
    @StringRes titleRes: Int,
    @StringRes summaryRes: Int,
) : Pref<Int, SeekBarPreference, Int>(defaultValue, titleRes, summaryRes) {
    override fun save(sharedPreferences: SharedPreferences, value: Int) {
        sharedPreferences.edit().putInt(key(), value).apply()
    }

    override fun createPref(context: Context): SeekBarPreference = SeekBarPreference(context)

    override fun getValue(sharedPreferences: SharedPreferences): Int =
        sharedPreferences.getInt(key(), defaultValue)
}

sealed class IntListPref(
    defaultValue: Int,
    @StringRes titleRes: Int,
    @StringRes summaryRes: Int,
    @ArrayRes val titlesResourceId: Int,
    @ArrayRes val valuesResourceId: Int,
) : Pref<Int, ListPreference, String>(defaultValue, titleRes, summaryRes) {
    override fun save(sharedPreferences: SharedPreferences, value: Int) {
        sharedPreferences.edit().putString(key(), value.toString()).apply()
    }

    override fun toPrefValue(value: Int): String = value.toString()

    override fun fromPrefValue(prefValue: String): Int = prefValue.toInt()

    override fun createPref(context: Context): ListPreference =
        ListPreference(context).apply {
            setEntries(titlesResourceId)
            dialogTitle = resolveSummary(context)
            setEntryValues(valuesResourceId)
        }

    override fun getValue(sharedPreferences: SharedPreferences): Int =
        (sharedPreferences.getString(key(), defaultValue.toString()) ?: defaultValue.toString()).toInt()
}
