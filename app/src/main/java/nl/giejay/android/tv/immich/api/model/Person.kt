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
    val isHidden: Boolean = false,
    val birthDate: String? = null,
)

@Serializable
data class PeopleResponse(
    val total: Int = 0,
    val hasNextPage: Boolean = false,
    val people: List<Person> = emptyList(),
    val hidden: Int = 0,
)

/** `GET /people/{id}/statistics`: how many assets the person appears in (Immich 2.x returns `assets`). */
@Serializable
data class PersonStatistics(
    val assets: Int? = null,
    val total: Int? = null,
    val hidden: Int = 0,
) {
    val count: Int get() = assets ?: total ?: 0
}

