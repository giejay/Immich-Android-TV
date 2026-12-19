package nl.giejay.android.tv.immich.api.serializer

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.nullable
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Date
import java.util.UUID

/**
 * Shared JSON instance for Immich API traffic (ADR 0004):
 * - `ignoreUnknownKeys` tolerates extra v3 fields
 * - `explicitNulls = false` omits null request parameters (e.g. `/search/random` without `page`/`order`)
 * - `coerceInputValues = true` falls back to Kotlin defaults when optional fields arrive null
 * - `encodeDefaults = true` includes non-null request defaults (`size`, `withExif`)
 */
@OptIn(ExperimentalSerializationApi::class)
val ApiJson: Json = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
    coerceInputValues = true
    encodeDefaults = true
}

object DateSerializer : KSerializer<Date> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("ImmichDate", PrimitiveKind.STRING)

    override fun serialize(encoder: Encoder, value: Date) {
        encoder.encodeString(DateTimeFormatter.ISO_INSTANT.format(value.toInstant()))
    }

    override fun deserialize(decoder: Decoder): Date {
        val raw = decoder.decodeString().trim()
        val instant = parseFlexibleInstant(raw)
        return Date.from(instant)
    }

    private fun parseFlexibleInstant(value: String): Instant =
        runCatching { OffsetDateTime.parse(value).toInstant() }
            .recoverCatching { Instant.parse(value) }
            .recoverCatching { LocalDateTime.parse(value).toInstant(ZoneOffset.UTC) }
            .recoverCatching { LocalDate.parse(value).atStartOfDay().toInstant(ZoneOffset.UTC) }
            .getOrElse { throw DateTimeParseException("Unparseable date: $value", value, 0, it) }
}

object UuidSerializer : KSerializer<UUID> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("UUID", PrimitiveKind.STRING)

    override fun serialize(encoder: Encoder, value: UUID) {
        encoder.encodeString(value.toString())
    }

    override fun deserialize(decoder: Decoder): UUID =
        UUID.fromString(decoder.decodeString())
}

/** Accepts JSON null, string, or numeric elements so `duration` works across Immich v2 and v3. */
object FlexibleNullableStringListSerializer : KSerializer<List<String?>> {
    private val delegate = ListSerializer(String.serializer().nullable)
    override val descriptor: SerialDescriptor = delegate.descriptor

    override fun serialize(encoder: Encoder, value: List<String?>) {
        delegate.serialize(encoder, value)
    }

    override fun deserialize(decoder: Decoder): List<String?> {
        val jsonDecoder = decoder as? JsonDecoder ?: return delegate.deserialize(decoder)
        val element = jsonDecoder.decodeJsonElement() as? JsonArray
        return element?.map { item ->
            when {
                item is JsonNull -> null
                item is JsonPrimitive && !item.isString -> item.longOrNull?.toString() ?: item.content
                item is JsonPrimitive -> item.content
                else -> item.toString()
            }
        } ?: emptyList()
    }
}

/**
 * Reads a scalar that Immich sends as a string on v2 and as a number on v3 (`duration`:
 * `"0:00:30.528"` vs `30528` milliseconds), keeping the raw text so callers parse one type.
 */
object FlexibleNullableStringSerializer : KSerializer<String?> {
    private val delegate = String.serializer().nullable
    override val descriptor: SerialDescriptor = delegate.descriptor

    override fun serialize(encoder: Encoder, value: String?) {
        delegate.serialize(encoder, value)
    }

    override fun deserialize(decoder: Decoder): String? {
        val jsonDecoder = decoder as? JsonDecoder ?: return delegate.deserialize(decoder)
        return when (val element = jsonDecoder.decodeJsonElement()) {
            is JsonNull -> null
            is JsonPrimitive -> element.content
            else -> element.toString()
        }
    }
}
