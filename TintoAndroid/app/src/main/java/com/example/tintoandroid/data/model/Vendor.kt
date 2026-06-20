package com.example.tintoandroid.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.util.UUID

@Serializable
data class Vendor(
    @Serializable(with = UUIDSerializer::class) val id: UUID,
    val name: String,
    val address: String? = null,
    val country: String? = null,
    val email: String? = null,
    @SerialName("phone_number") val phoneNumber: String? = null,
    @SerialName("instagram_url") val instagramUrl: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null
) {
    fun toCafe(): Cafe = Cafe(
        id = id,
        name = name,
        address = address ?: "",
        country = country ?: "",
        instagramURL = instagramUrl,
        email = email,
        phoneNumber = phoneNumber,
        location = if (latitude != null && longitude != null) Cafe.Location(latitude, longitude) else null
    )
}
