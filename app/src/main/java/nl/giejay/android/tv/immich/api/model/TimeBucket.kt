package nl.giejay.android.tv.immich.api.model

import kotlinx.serialization.Serializable
import nl.giejay.android.tv.immich.api.serializer.FlexibleNullableStringListSerializer
import java.time.Instant
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.time.format.DateTimeParseException

@Serializable
data class TimeBucketSummary(
    val timeBucket: String,
    val count: Int,
)

/**
 * Struct-of-arrays response from GET /timeline/bucket.
 * Mirror of server TimeBucketAssetResponseSchema (server/src/dtos/time-bucket.dto.ts).
 */
@Serializable
data class TimeBucketAssetsResponse(
    val id: List<String> = emptyList(),
    val ownerId: List<String> = emptyList(),
    val ratio: List<Double> = emptyList(),
    val isFavorite: List<Boolean> = emptyList(),
    val visibility: List<String> = emptyList(),
    val isTrashed: List<Boolean> = emptyList(),
    val isImage: List<Boolean> = emptyList(),
    val thumbhash: List<String?> = emptyList(),
    val fileCreatedAt: List<String> = emptyList(),
    val localOffsetHours: List<Double> = emptyList(),
    @Serializable(with = FlexibleNullableStringListSerializer::class)
    val duration: List<String?> = emptyList(),
    val city: List<String?> = emptyList(),
    val country: List<String?> = emptyList(),
)

/**
 * Per-item shape the Timeline UI works with, produced by unzipping [TimeBucketAssetsResponse].
 * Intentionally distinct from [Asset] — bucket responses omit people/path data and, but for the
 * place, EXIF.
 */
data class TimelineAsset(
    val id: String,
    val ratio: Double,
    val isFavorite: Boolean,
    val isImage: Boolean,
    val thumbhash: String?,
    val fileCreatedAt: OffsetDateTime,
    val localOffsetHours: Double,
    val duration: String?,
    val city: String? = null,
    val country: String? = null,
)

fun TimeBucketAssetsResponse.toTimelineAssets(): List<TimelineAsset> =
    id.indices.map { i ->
        TimelineAsset(
            id = id[i],
            ratio = ratio.getOrElse(i) { 1.0 },
            isFavorite = isFavorite.getOrElse(i) { false },
            isImage = isImage.getOrElse(i) { true },
            thumbhash = thumbhash.getOrNull(i),
            fileCreatedAt = parseTimelineTimestamp(fileCreatedAt[i]),
            localOffsetHours = localOffsetHours.getOrElse(i) { 0.0 },
            duration = duration.getOrNull(i),
            city = city.getOrNull(i),
            country = country.getOrNull(i),
        )
    }

/**
 * Immich often returns UTC timestamps with the offset stripped (e.g. `2024-05-12T15:30:00.123`),
 * which [OffsetDateTime.parse] rejects. Treat offset-less values as UTC.
 */
internal fun parseTimelineTimestamp(value: String): OffsetDateTime {
    val trimmed = value.trim()
    return try {
        OffsetDateTime.parse(trimmed)
    } catch (_: DateTimeParseException) {
        try {
            Instant.parse(trimmed).atOffset(ZoneOffset.UTC)
        } catch (_: DateTimeParseException) {
            LocalDateTime.parse(trimmed).atOffset(ZoneOffset.UTC)
        }
    }
}
