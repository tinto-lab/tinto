package tinto.repository

import io.smallrye.mutiny.coroutines.awaitSuspending
import io.vertx.mutiny.sqlclient.Pool
import io.vertx.mutiny.sqlclient.Row
import io.vertx.mutiny.sqlclient.Tuple
import jakarta.enterprise.context.ApplicationScoped
import tinto.model.ReviewSummary
import tinto.model.VendorReview
import java.util.UUID

@ApplicationScoped
class VendorReviewRepository(
    private val client: Pool
) {

    private fun rowToReview(row: Row) = VendorReview(
        id = row.getUUID("id"),
        vendorId = row.getUUID("vendor_id"),
        customerId = row.getUUID("customer_id"),
        reviewerName = row.getString("reviewer_name"),
        rating = row.getInteger("rating"),
        comment = row.getString("comment"),
        createdAt = row.getOffsetDateTime("created_at"),
        hiddenAt = row.getOffsetDateTime("hidden_at"),
    )

    suspend fun create(vendorId: UUID, customerId: UUID, rating: Int, comment: String?): VendorReview {
        val rows = client.preparedQuery(
            """
            INSERT INTO vendor_reviews (vendor_id, customer_id, rating, comment)
            VALUES ($1, $2, $3, $4)
            RETURNING id
            """.trimIndent()
        ).execute(Tuple.of(vendorId, customerId, rating, comment)).awaitSuspending()
        val id = rows.first().getUUID("id")
        return findById(id)!!
    }

    suspend fun findById(id: UUID): VendorReview? {
        val rows = client.preparedQuery(
            """
            SELECT vr.*, u.name AS reviewer_name
            FROM vendor_reviews vr
            JOIN users u ON u.id = vr.customer_id
            WHERE vr.id = $1
            """.trimIndent()
        ).execute(Tuple.of(id)).awaitSuspending()
        return rows.firstOrNull()?.let { rowToReview(it) }
    }

    suspend fun findByVendor(vendorId: UUID): List<VendorReview> {
        val rows = client.preparedQuery(
            """
            SELECT vr.*, u.name AS reviewer_name
            FROM vendor_reviews vr
            JOIN users u ON u.id = vr.customer_id
            WHERE vr.vendor_id = $1 AND vr.hidden_at IS NULL
            ORDER BY vr.created_at DESC
            """.trimIndent()
        ).execute(Tuple.of(vendorId)).awaitSuspending()
        return rows.map { rowToReview(it) }
    }

    /** Hides a review (idempotent). Returns true if a row was hidden by this call. */
    suspend fun hide(id: UUID): Boolean {
        val rows = client.preparedQuery(
            "UPDATE vendor_reviews SET hidden_at = now() WHERE id = $1 AND hidden_at IS NULL"
        ).execute(Tuple.of(id)).awaitSuspending()
        return rows.rowCount() > 0
    }

    suspend fun getSummary(vendorId: UUID): ReviewSummary {
        val rows = client.preparedQuery(
            "SELECT COALESCE(AVG(rating), 0) AS average_rating, COUNT(*) AS total_count FROM vendor_reviews WHERE vendor_id = $1 AND hidden_at IS NULL"
        ).execute(Tuple.of(vendorId)).awaitSuspending()
        val row = rows.first()
        return ReviewSummary(
            averageRating = row.getDouble("average_rating"),
            totalCount = row.getLong("total_count"),
        )
    }
}
