package com.example.tintoandroid.data.model

import kotlinx.serialization.Serializable
import java.util.UUID
import java.util.Date

@Serializable
data class Review(
    @Serializable(with = UUIDSerializer::class) val id: UUID,
    @Serializable(with = UUIDSerializer::class) val vendorId: UUID,
    @Serializable(with = UUIDSerializer::class) val customerId: UUID,
    val reviewerName: String,
    val rating: Int,
    val comment: String? = null,
    @Serializable(with = DateSerializer::class) val createdAt: Date
)

@Serializable
data class ReviewSummary(
    val averageRating: Double,
    val totalCount: Int
)
