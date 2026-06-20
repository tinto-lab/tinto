package com.example.tintoandroid.data.model

import kotlinx.serialization.Serializable
import java.util.UUID

@Serializable
data class User(
    @Serializable(with = UUIDSerializer::class) val id: UUID,
    val name: String,
    val email: String,
    val userTypes: List<UserType>
) {
    @Serializable
    enum class UserType {
        BUSINESS, CUSTOMER;

        val displayName: String
            get() = when (this) {
                CUSTOMER -> "Customer"
                BUSINESS -> "Business Owner"
            }
    }
}
