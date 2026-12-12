package dev.nikomaru.raceassist.data.value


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