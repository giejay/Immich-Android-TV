package nl.giejay.android.tv.immich.api.model

import kotlinx.serialization.Serializable
import nl.giejay.android.tv.immich.api.serializer.DateSerializer
import nl.giejay.android.tv.immich.api.serializer.FlexibleNullableStringSerializer
import java.util.Date

@Serializable
data class AssetExifInfo(
    val description: String? = null,
    val orientation: Int? = null,
    val exifImageWidth: Int? = null,
    val exifImageHeight: Int? = null,
    val city: String? = null,
    val state: String? = null,
    val country: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    @Serializable(with = DateSerializer::class)
    val dateTimeOriginal: Date? = null,
    val make: String? = null,
    val model: String? = null,
    val lensModel: String? = null,
    val fNumber: Double? = null,
    val focalLength: Double? = null,
    val exposureTime: String? = null,
    val iso: Int? = null,
    val fileSizeInByte: Long? = null,
)

@Serializable
data class Tag(
    val color: String? = null,
    @Serializable(with = DateSerializer::class)
    val createdAt: Date,
    val name: String,
    val value: String = "",
)

@Serializable
data class Asset(
    val id: String,
    val type: String,
    val deviceAssetId: String? = null,
    val exifInfo: AssetExifInfo? = null,
    @Serializable(with = DateSerializer::class)
    val fileCreatedAt: Date? = null,
    @Serializable(with = DateSerializer::class)
    val fileModifiedAt: Date? = null,
    val albumName: String? = null,
    val people: List<Person>? = null,
    val tags: List<Tag>? = null,
    val originalPath: String? = null,
    val originalFileName: String? = null,
    val isFavorite: Boolean = false,
    /** Size as shown, so after rotation; Immich sends it since 2.5. */
    val width: Int? = null,
    val height: Int? = null,
    /**
     * Video length as Immich sends it: `H:MM:SS.ffffff` on v2, milliseconds on v3; zero or null
     * for photos. Parse it with [nl.giejay.android.tv.immich.timeline.TimelineVideoDuration].
     */
    @Serializable(with = FlexibleNullableStringSerializer::class)
    val duration: String? = null,
)
