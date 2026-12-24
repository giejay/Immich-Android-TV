package nl.giejay.android.tv.immich.album.details

import nl.giejay.android.tv.immich.api.model.Asset
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.util.Date

/** Noon in the device's zone, so the day is the same whatever zone the tests run in. */
private fun noonOn(day: String): OffsetDateTime =
    LocalDate.parse(day).atTime(12, 0).atZone(ZoneId.systemDefault()).toOffsetDateTime()

internal fun photosOn(day: String, numbers: IntRange, type: String = "IMAGE"): List<Asset> =
    numbers.map { Asset(id = "$day-$it", type = type, fileCreatedAt = Date.from(noonOn(day).toInstant())) }
