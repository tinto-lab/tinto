package com.example.tintoandroid.data.model

import kotlinx.serialization.Serializable
import java.util.UUID
import java.util.Date

@Serializable
data class LoyaltyCard(
    @Serializable(with = UUIDSerializer::class) val id: UUID,
    @Serializable(with = UUIDSerializer::class) val vendorId: UUID,
    @Serializable(with = UUIDSerializer::class) val programId: UUID,
    val goalCount: Int,
    val stampCount: Int,
    val status: Status,
    @Serializable(with = DateSerializer::class) val programStartedAt: Date
) {
    @Serializable
    enum class Status {
        active, redeemable, redeemed
    }
}
