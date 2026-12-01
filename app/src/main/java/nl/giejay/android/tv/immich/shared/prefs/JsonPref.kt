package nl.giejay.android.tv.immich.shared.prefs

import android.content.Context
import android.content.SharedPreferences
import androidx.annotation.StringRes
import androidx.preference.Preference
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import timber.log.Timber

@OptIn(ExperimentalSerializationApi::class)
internal val DefaultPrefJson: Json = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
    coerceInputValues = true
}

/**
 * Typed JSON-backed preference serialized with `kotlinx.serialization` (P3 / ADR 0004).
 *
 * When the key has not been stored yet, [migrate] gets one chance to build an initial value from
 * legacy keys in [SharedPreferences] and persist it without deleting the legacy keys.
 */
sealed class JsonPref<T>(
    defaultValue: T,
    private val serializer: KSerializer<T>,
    @StringRes titleRes: Int = 0,
    @StringRes summaryRes: Int = 0,
    private val json: Json = DefaultPrefJson,
) : Pref<T, Preference, String>(defaultValue, titleRes, summaryRes) {

    open fun migrate(sharedPreferences: SharedPreferences): T? = null

    override fun toPrefValue(value: T): String =
        json.encodeToString(serializer, value)

    override fun fromPrefValue(prefValue: String): T =
        if (prefValue.isBlank()) {
            defaultValue
        } else {
            runCatching { json.decodeFromString(serializer, prefValue) }
                .onFailure { Timber.w(it, "Could not decode JsonPref %s, falling back to default", key()) }
                .getOrDefault(defaultValue)
        }

    override fun getValue(sharedPreferences: SharedPreferences): T =
        if (sharedPreferences.contains(key())) {
            val raw = sharedPreferences.getString(key(), null)
            if (raw != null) fromPrefValue(raw) else defaultValue
        } else {
            migrate(sharedPreferences)?.also { migrated ->
                save(sharedPreferences, migrated)
            } ?: defaultValue
        }

    override fun save(sharedPreferences: SharedPreferences, value: T) {
        sharedPreferences.edit()?.putString(key(), toPrefValue(value))?.apply()
    }

    override fun createPref(context: Context): Preference =
        Preference(context).apply { key = key() }
}
