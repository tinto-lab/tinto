package tinto.model

import java.time.OffsetDateTime
import java.util.UUID

data class VendorReview(
    val id: UUID,
    val vendorId: UUID,
    val customerId: UUID,
    val reviewerName: String,
    val rating: Int,
    val comment: String?,
    val createdAt: OffsetDateTime,
)

data class ReviewSummary(
    val averageRating: Double,
    val totalCount: Long,
)

data class CreateReviewRequest(
    val rating: Int,
    val comment: String?,
)
