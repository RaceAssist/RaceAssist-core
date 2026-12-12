package dev.nikomaru.raceassist.data.value

import dev.nikomaru.raceassist.data.utils.IdentifiableRaceIdSerializer
import kotlinx.serialization.Serializable

// Stored as the plain id string, the format the race and result files have always used
@Serializable(with = IdentifiableRaceIdSerializer::class)
interface IdentifiableRaceId {
    val raceId: String
}

data class RaceId(override val raceId: String) : IdentifiableRaceId{
    override fun toString(): String {
        return raceId
    }
}

data class OperateRaceId(override val raceId: String) : IdentifiableRaceId{
    override fun toString(): String{
        return raceId
    }
}