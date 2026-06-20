package com.example.tintoandroid.data.model

import kotlinx.serialization.Serializable
import java.util.UUID
import java.util.Date

@Serializable
data class LoyaltyProgram(
    @Serializable(with = UUIDSerializer::class) val id: UUID,
    @Serializable(with = UUIDSerializer::class) val vendorId: UUID,
    val goalCount: Int,
    val active: Boolean,
    @Serializable(with = DateSerializer::class) val createdAt: Date
)
