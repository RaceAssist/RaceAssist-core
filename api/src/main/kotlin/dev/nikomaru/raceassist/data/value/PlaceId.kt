package dev.nikomaru.raceassist.data.value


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

