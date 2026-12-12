package dev.nikomaru.raceassist.data.value

import dev.nikomaru.raceassist.data.utils.IdentifiablePlaceIdSerializer
import kotlinx.serialization.Serializable

// Stored as the plain id string, the format the place files have always used
@Serializable(with = IdentifiablePlaceIdSerializer::class)
interface IdentifiablePlaceId{
    val placeId: String
}


data class PlaceId(override val placeId: String): IdentifiablePlaceId{
    override fun toString(): String {
        return placeId
    }
}

data class OperatePlaceId(override val placeId: String): IdentifiablePlaceId{
    override fun toString(): String {
        return placeId
    }
}

