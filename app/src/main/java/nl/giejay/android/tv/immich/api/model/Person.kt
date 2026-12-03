package nl.giejay.android.tv.immich.api.model

import kotlinx.serialization.Serializable
import nl.giejay.android.tv.immich.api.serializer.UuidSerializer
import java.util.UUID

@Serializable
data class Person(
    val name: String? = null,
    @Serializable(with = UuidSerializer::class)
    val id: UUID,
    val thumbnailPath: String = "",
)

@Serializable
data class PeopleResponse(
    val total: Int = 0,
    val hasNextPage: Boolean = false,
    val people: List<Person> = emptyList(),
)
