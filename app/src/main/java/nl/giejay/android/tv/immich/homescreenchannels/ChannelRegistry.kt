package nl.giejay.android.tv.immich.homescreenchannels

import kotlinx.serialization.Serializable
import nl.giejay.android.tv.immich.api.serializer.ApiJson
import nl.giejay.android.tv.immich.shared.prefs.PreferenceManager
import timber.log.Timber

private const val PREF_KEY = "home_screen_channel_registry"
private const val MAX_EXCLUDED_ASSET_IDS_PER_CHANNEL = 200

/**
 * Local bookkeeping the TvProvider doesn't give us for free: which asset ids the user explicitly
 * removed a card for, per channel (keyed by that channel's internalProviderId - see
 * [HomeScreenChannelManager]), so a later sync doesn't reinsert them.
 */
@Serializable
data class ChannelRegistry(
    val excludedAssetIdsByChannel: Map<String, List<String>> = emptyMap(),
    val lastSyncedAtMs: Long = 0L,
)

object ChannelRegistryStore {

    @Synchronized
    fun load(): ChannelRegistry {
        val json = PreferenceManager.sharedPreference.getString(PREF_KEY, null) ?: return ChannelRegistry()
        return try {
            ApiJson.decodeFromString<ChannelRegistry>(json)
        } catch (e: Exception) {
            Timber.w(e, "Could not parse home screen channel registry, resetting it")
            ChannelRegistry()
        }
    }

    @Synchronized
    private fun save(registry: ChannelRegistry) {
        val encoded = ApiJson.encodeToString(ChannelRegistry.serializer(), registry)
        PreferenceManager.sharedPreference.edit().putString(PREF_KEY, encoded).apply()
    }

    @Synchronized
    private fun update(mutate: (ChannelRegistry) -> ChannelRegistry) {
        save(mutate(load()))
    }

    fun excludedAssetIds(channelInternalId: String): List<String> =
        load().excludedAssetIdsByChannel[channelInternalId] ?: emptyList()

    fun lastSyncedAtMs(): Long = load().lastSyncedAtMs

    fun recordSync(timestampMs: Long) {
        update { registry -> registry.copy(lastSyncedAtMs = timestampMs) }
    }

    /** Lets the next sync run right away, for when the channels are missing or out of date. */
    fun clearLastSync() = recordSync(0L)

    fun addExcludedAssetId(channelInternalId: String, assetId: String) {
        update { registry ->
            val current = registry.excludedAssetIdsByChannel[channelInternalId] ?: emptyList()
            val updated = (current + assetId).distinct().takeLast(MAX_EXCLUDED_ASSET_IDS_PER_CHANNEL)
            registry.copy(
                excludedAssetIdsByChannel = registry.excludedAssetIdsByChannel + (channelInternalId to updated),
            )
        }
    }
}
