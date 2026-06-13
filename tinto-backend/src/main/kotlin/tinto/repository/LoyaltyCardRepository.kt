package tinto.repository

import io.smallrye.mutiny.coroutines.awaitSuspending
import io.vertx.mutiny.sqlclient.Pool
import io.vertx.mutiny.sqlclient.Row
import io.vertx.mutiny.sqlclient.SqlClient
import io.vertx.mutiny.sqlclient.Tuple
import jakarta.enterprise.context.ApplicationScoped
import tinto.model.LoyaltyCard
import tinto.model.LoyaltyCardStatus
import tinto.model.LoyaltyProgram
import tinto.model.ProgramStats
import java.util.UUID

@ApplicationScoped
class LoyaltyCardRepository(
    private val client: Pool
) {

    private fun rowToCard(row: Row) = LoyaltyCard(
        id = row.getUUID("id"),
        customerId = row.getUUID("customer_id"),
        vendorId = row.getUUID("vendor_id"),
        programId = row.getUUID("program_id"),
        goalCount = row.getInteger("goal_count"),
        stampCount = row.getInteger("stamp_count"),
        status = LoyaltyCardStatus.valueOf(row.getString("status")),
        createdAt = row.getOffsetDateTime("created_at"),
        programStartedAt = row.getOffsetDateTime("program_started_at"),
    )

    private val selectWithGoal = """
        SELECT lc.*, lp.goal_count, lp.created_at AS program_started_at
        FROM loyalty_cards lc
        JOIN loyalty_programs lp ON lp.id = lc.program_id
    """.trimIndent()

    suspend fun findActive(customerId: UUID, vendorId: UUID, txClient: SqlClient? = null): LoyaltyCard? {
        val rows = (txClient ?: client).preparedQuery(
            "$selectWithGoal WHERE lc.customer_id = $1 AND lc.vendor_id = $2 AND lc.status = 'active'"
        ).execute(Tuple.of(customerId, vendorId)).awaitSuspending()
        return rows.firstOrNull()?.let { rowToCard(it) }
    }

    suspend fun create(customerId: UUID, vendorId: UUID, program: LoyaltyProgram, txClient: SqlClient? = null): LoyaltyCard {
        val rows = (txClient ?: client).preparedQuery(
            """
            INSERT INTO loyalty_cards (customer_id, vendor_id, program_id)
            VALUES ($1, $2, $3)
            RETURNING *
            """.trimIndent()
        ).execute(Tuple.of(customerId, vendorId, program.id)).awaitSuspending()
        val id = rows.first().getUUID("id")
        return findById(id, txClient)!!
    }

    suspend fun incrementAndGet(cardId: UUID, txClient: SqlClient? = null): LoyaltyCard {
        (txClient ?: client).preparedQuery(
            "UPDATE loyalty_cards SET stamp_count = stamp_count + 1 WHERE id = $1"
        ).execute(Tuple.of(cardId)).awaitSuspending()
        return findById(cardId, txClient)!!
    }

    suspend fun updateStatus(cardId: UUID, status: String, txClient: SqlClient? = null): LoyaltyCard {
        (txClient ?: client).preparedQuery(
            "UPDATE loyalty_cards SET status = $1 WHERE id = $2"
        ).execute(Tuple.of(status, cardId)).awaitSuspending()
        return findById(cardId, txClient)!!
    }

    suspend fun findByCustomerAndVendor(
        customerId: UUID,
        vendorId: UUID,
        statuses: Set<LoyaltyCardStatus>? = null,
        txClient: SqlClient? = null,
    ): List<LoyaltyCard> {
        val statusFilter = if (statuses != null) " AND lc.status = ANY(\$3)" else ""
        val query = "$selectWithGoal WHERE lc.customer_id = \$1 AND lc.vendor_id = \$2$statusFilter ORDER BY lc.created_at DESC"
        val tuple = if (statuses != null)
            Tuple.of(customerId, vendorId, statuses.map { it.name }.toTypedArray())
        else
            Tuple.of(customerId, vendorId)
        return (txClient ?: client).preparedQuery(query).execute(tuple).awaitSuspending().map { rowToCard(it) }
    }

    suspend fun findByCustomer(
        customerId: UUID,
        statuses: Set<LoyaltyCardStatus>? = null,
        txClient: SqlClient? = null,
    ): List<LoyaltyCard> {
        val statusFilter = if (statuses != null) " AND lc.status = ANY(\$2)" else ""
        val query = "$selectWithGoal WHERE lc.customer_id = \$1$statusFilter ORDER BY lc.created_at DESC"
        val tuple = if (statuses != null)
            Tuple.of(customerId, statuses.map { it.name }.toTypedArray())
        else
            Tuple.of(customerId)
        return (txClient ?: client).preparedQuery(query).execute(tuple).awaitSuspending().map { rowToCard(it) }
    }

    suspend fun findById(cardId: UUID, txClient: SqlClient? = null): LoyaltyCard? {
        val rows = (txClient ?: client).preparedQuery(
            "$selectWithGoal WHERE lc.id = $1"
        ).execute(Tuple.of(cardId)).awaitSuspending()
        return rows.firstOrNull()?.let { rowToCard(it) }
    }

    suspend fun countByVendorAndProgram(vendorId: UUID, programId: UUID, txClient: SqlClient? = null): ProgramStats {
        val rows = (txClient ?: client).preparedQuery(
            """
            SELECT
              COUNT(*) FILTER (WHERE status = 'active')     AS active_count,
              COUNT(*) FILTER (WHERE status = 'redeemable') AS redeemable_count,
              COUNT(*) FILTER (WHERE status = 'redeemed')   AS redeemed_count
            FROM loyalty_cards
            WHERE vendor_id = $1 AND program_id = $2
            """.trimIndent()
        ).execute(Tuple.of(vendorId, programId)).awaitSuspending()
        val row = rows.first()
        return ProgramStats(
            activeCount = row.getLong("active_count"),
            redeemableCount = row.getLong("redeemable_count"),
            redeemedCount = row.getLong("redeemed_count"),
        )
    }
}
