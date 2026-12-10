package nl.giejay.android.tv.immich.shared.prefs

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.distinctUntilChanged

class FakeAppPreferences(
    initialValues: Map<String, Any?> = emptyMap(),
) : AppPreferences {

    private val state = MutableStateFlow(initialValues)

    @Suppress("UNCHECKED_CAST")
    override fun <T> get(key: Pref<T, *, *>): T {
        val current = state.value
        return if (current.containsKey(key.key())) {
            current[key.key()] as T
        } else {
            key.defaultValue
        }
    }

    override fun <T, PREFTYPE> save(key: Pref<T, *, PREFTYPE>, value: T) {
        val normalized: Any? = if (key === HOST_NAME && value is String) {
            value.removeSuffix("/")
        } else {
            value
        }
        state.value = state.value + (key.key() to normalized)
    }

    override fun <T> observe(key: Pref<T, *, *>): Flow<T> =
        state.map { get(key) }.distinctUntilChanged()
}
