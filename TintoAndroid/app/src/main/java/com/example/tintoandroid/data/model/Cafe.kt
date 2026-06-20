package com.example.tintoandroid.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.util.UUID

@Serializable
data class Cafe(
    @Serializable(with = UUIDSerializer::class) val id: UUID,
    val name: String,
    val address: String,
    val country: String,
    @SerialName("instagram_url") val instagramURL: String? = null,
    val email: String? = null,
    @SerialName("phone_number") val phoneNumber: String? = null,
    val location: Location? = null
) {
    @Serializable
    data class Location(
        val latitude: Double,
        val longitude: Double
    )
}
