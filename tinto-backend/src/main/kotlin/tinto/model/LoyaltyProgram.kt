package tinto.model

import java.time.OffsetDateTime
import java.util.UUID

data class LoyaltyProgram(
    val id: UUID,
    val vendorId: UUID,
    val goalCount: Int,
    val active: Boolean,
    val createdAt: OffsetDateTime,
    val staticQrCooldownHours: Int,
)
