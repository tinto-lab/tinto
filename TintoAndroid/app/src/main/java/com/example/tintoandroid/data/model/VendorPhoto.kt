package com.example.tintoandroid.data.model

import kotlinx.serialization.Serializable
import java.util.UUID
import java.util.Date

@Serializable
data class VendorPhoto(
    @Serializable(with = UUIDSerializer::class) val id: UUID,
    @Serializable(with = UUIDSerializer::class) val vendorId: UUID,
    val url: String,
    val contentType: String,
    val fileSize: Int,
    @Serializable(with = DateSerializer::class) val createdAt: Date
)
