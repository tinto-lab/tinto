package tinto.model

import java.time.OffsetDateTime
import java.util.UUID

data class Vendor(
    val id: UUID,
    val ownerId: UUID,
    val name: String,
    val instagramUrl: String?,
    val email: String?,
    val phoneNumber: String?,
    val latitude: Double?,
    val longitude: Double?,
    val country: String?,
    val address: String?,
    val createdAt: OffsetDateTime,
    val hasActiveLoyaltyProgram: Boolean,
) {
    data class Location(val latitude: Double, val longitude: Double)

    val location: Location?
        get() = if (latitude != null && longitude != null) Location(latitude, longitude) else null
}
