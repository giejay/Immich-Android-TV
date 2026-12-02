package nl.giejay.android.tv.immich.shared.prefs

import android.content.SharedPreferences
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import javax.inject.Inject
import javax.inject.Singleton

interface AppPreferences {
    fun <T> get(key: Pref<T, *, *>): T
    fun <T, PREFTYPE> save(key: Pref<T, *, PREFTYPE>, value: T)
    fun <T> observe(key: Pref<T, *, *>): Flow<T>

    val hostName: String
        get() = get(HOST_NAME).replace("\\s".toRegex(), "").removeSuffix("/")

    fun isLoggedIn(): Boolean {
        val host = hostName
        val apiKey = get(API_KEY)
        return host.isNotBlank() && apiKey.isNotBlank() && host.toHttpUrlOrNull() != null
    }
}

@Singleton
class SharedAppPreferences @Inject constructor(
    private val sharedPreferences: SharedPreferences,
) : AppPreferences {

    override fun <T> get(key: Pref<T, *, *>): T =
        key.getValue(sharedPreferences)

    override fun <T, PREFTYPE> save(key: Pref<T, *, PREFTYPE>, value: T) {
        if (PreferenceManager.isInitialized()) {
            PreferenceManager.save(key, value)
        } else {
            key.save(sharedPreferences, value)
        }
    }

    override fun <T> observe(key: Pref<T, *, *>): Flow<T> = callbackFlow {
        val targetKey = key.key()
        trySend(key.getValue(sharedPreferences))
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { prefs, changedKey ->
            if (changedKey == null || changedKey == targetKey) {
                trySend(key.getValue(prefs))
            }
        }
        sharedPreferences.registerOnSharedPreferenceChangeListener(listener)
        awaitClose {
            sharedPreferences.unregisterOnSharedPreferenceChangeListener(listener)
        }
    }.distinctUntilChanged()
}
