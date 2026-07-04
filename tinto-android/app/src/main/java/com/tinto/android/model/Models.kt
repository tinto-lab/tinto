package com.tinto.android.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/*
 * Plain serializable data classes, ported 1:1 from tinto-ios/Models.
 * IDs are UUID strings; dates are ISO-8601 strings (see ui/Format.kt).
 * The backend calls cafes "vendors" — the `vendorId` SerialNames mirror the
 * iOS CodingKeys that map vendorId → cafeId.
 */

@Serializable
data class Cafe(
    val id: String,
    val name: String,
    val address: String,
    val country: String,
    @SerialName("instagram_url") val instagramUrl: String? = null,
    val email: String? = null,
    @SerialName("phone_number") val phoneNumber: String? = null,
    val location: Location,
    val hasActiveLoyaltyProgram: Boolean,
    val staticQrEnabled: Boolean,
) {
    @Serializable
    data class Location(val latitude: Double, val longitude: Double)
}

@Serializable
data class CafePhoto(
    val id: String,
    @SerialName("vendorId") val cafeId: String,
    val url: String,
    val contentType: String,
    val fileSize: Long,
    val createdAt: String,
)

@Serializable
data class LoyaltyCard(
    val id: String,
    @SerialName("vendorId") val cafeId: String,
    val programId: String,
    val goalCount: Int,
    val stampCount: Int,
    val status: Status,
    val programStartedAt: String,
) {
    @Serializable
    enum class Status {
        @SerialName("active") ACTIVE,
        @SerialName("redeemable") REDEEMABLE,
        @SerialName("redeemed") REDEEMED,
    }
}

@Serializable
data class LoyaltyProgram(
    val id: String,
    @SerialName("vendorId") val cafeId: String,
    val goalCount: Int,
    val active: Boolean,
    val createdAt: String,
    val staticQrCooldownHours: Int = 0,
)

@Serializable
data class ProgramStats(
    val activeCount: Int,
    val redeemableCount: Int,
    val redeemedCount: Int,
)

@Serializable
data class Review(
    val id: String,
    @SerialName("vendorId") val cafeId: String,
    val customerId: String,
    val reviewerName: String,
    val rating: Int,
    val comment: String? = null,
    val createdAt: String,
)

@Serializable
data class ReviewSummary(
    val averageRating: Double,
    val totalCount: Int,
)

@Serializable
data class User(
    val id: String,
    val email: String,
    val name: String? = null,
    val roles: List<Role> = emptyList(),
) {
    /** Customer is the implicit baseline for every account; only BUSINESS is stored. */
    @Serializable
    enum class Role { BUSINESS }

    val isBusiness: Boolean get() = roles.contains(Role.BUSINESS)
}

/** The mode a user is currently operating in. Business mode requires the BUSINESS role. */
enum class UserMode(val displayName: String) {
    CUSTOMER("Customer"),
    BUSINESS("Business Owner"),
}

/** The kinds of user-generated content that can be reported. */
enum class ReportableType { REVIEW, PHOTO }

/** Reasons a user can give when reporting content; names match the backend enum. */
enum class ReportReason(val label: String) {
    SPAM("Spam or misleading"),
    HARASSMENT("Harassment or bullying"),
    HATE("Hate speech"),
    SEXUAL("Sexual content"),
    VIOLENCE("Violence"),
    OFF_TOPIC("Off-topic"),
    OTHER("Other"),
}
