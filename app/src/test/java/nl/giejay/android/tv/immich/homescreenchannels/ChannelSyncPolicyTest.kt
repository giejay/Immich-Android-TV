package nl.giejay.android.tv.immich.homescreenchannels

import com.google.common.truth.Truth.assertThat
import nl.giejay.android.tv.immich.api.serializer.ApiJson
import org.junit.Test

class ChannelSyncPolicyTest {

    @Test
    fun skipsNonForcedSyncWithinCooldown() {
        val lastSync = 1_000_000L
        val now = lastSync + FOREGROUND_SYNC_COOLDOWN_MS - 1L

        assertThat(shouldSkipSync(force = false, lastSyncedAtMs = lastSync, nowMs = now)).isTrue()
    }

    @Test
    fun allowsNonForcedSyncAtOrAfterCooldown() {
        val lastSync = 1_000_000L
        val now = lastSync + FOREGROUND_SYNC_COOLDOWN_MS

        assertThat(shouldSkipSync(force = false, lastSyncedAtMs = lastSync, nowMs = now)).isFalse()
    }

    @Test
    fun allowsSyncWhenForcedNeverSyncedOrClockMovesBackward() {
        val lastSync = 1_000_000L

        assertThat(shouldSkipSync(force = true, lastSyncedAtMs = lastSync, nowMs = lastSync + 1L)).isFalse()
        assertThat(shouldSkipSync(force = false, lastSyncedAtMs = 0L, nowMs = lastSync)).isFalse()
        assertThat(shouldSkipSync(force = false, lastSyncedAtMs = lastSync, nowMs = lastSync - 10L)).isFalse()
    }

    @Test
    fun defaultChannelSyncsOnlyWhenMissingOrBrowsable() {
        assertThat(shouldSyncDefaultChannelPrograms(existingChannelPresent = false, existingChannelBrowsable = false))
            .isTrue()
        assertThat(shouldSyncDefaultChannelPrograms(existingChannelPresent = true, existingChannelBrowsable = true))
            .isTrue()
        assertThat(shouldSyncDefaultChannelPrograms(existingChannelPresent = true, existingChannelBrowsable = false))
            .isFalse()
    }

    @Test
    fun selectsOnlyExistingBrowsableAlbumChannels() {
        val selected = setOf("a1", "a2", "a3")
        val existingBrowsable = mapOf("a1" to true, "a2" to false)

        assertThat(selectBrowsableAlbumChannels(selected, existingBrowsable)).containsExactly("a1")
        assertThat(selectBrowsableAlbumChannels(setOf("a2", "a3"), existingBrowsable)).isEmpty()
    }

    @Test
    fun decodesLegacyChannelRegistryWithoutLastSyncedAtMs() {
        val legacyJson = """{"excludedAssetIdsByChannel":{"default":["a1"]}}"""

        val registry = ApiJson.decodeFromString<ChannelRegistry>(legacyJson)

        assertThat(registry.lastSyncedAtMs).isEqualTo(0L)
        assertThat(registry.excludedAssetIdsByChannel["default"]).containsExactly("a1")
    }
}
