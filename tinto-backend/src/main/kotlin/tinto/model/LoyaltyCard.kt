package tinto.model

import java.time.OffsetDateTime
import java.util.UUID

enum class LoyaltyCardStatus { active, redeemable, redeemed }

data class LoyaltyCard(
    val id: UUID,
    val customerId: UUID,
    val vendorId: UUID,
    val programId: UUID,
    val goalCount: Int,
    val stampCount: Int,
    val status: LoyaltyCardStatus,
    val createdAt: OffsetDateTime,
    val programStartedAt: OffsetDateTime,
)
