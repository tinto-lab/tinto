package tinto.db

import io.smallrye.mutiny.coroutines.awaitSuspending
import io.vertx.mutiny.sqlclient.Pool
import io.vertx.mutiny.sqlclient.Tuple
import jakarta.enterprise.context.ApplicationScoped
import jakarta.inject.Inject
import tinto.model.LoyaltyProgram
import java.util.UUID

@ApplicationScoped
class LoyaltyProgramRepository {

    @Inject
    lateinit var client: Pool

    private fun rowToProgram(row: io.vertx.mutiny.sqlclient.Row) = LoyaltyProgram(
        id = row.getUUID("id"),
        vendorId = row.getUUID("vendor_id"),
        goalCount = row.getInteger("goal_count"),
        createdAt = row.getOffsetDateTime("created_at"),
    )

    suspend fun create(vendorId: UUID, goalCount: Int): LoyaltyProgram {
        val rows = client.preparedQuery(
            "INSERT INTO loyalty_programs (vendor_id, goal_count) VALUES ($1, $2) RETURNING *"
        ).execute(Tuple.of(vendorId, goalCount)).awaitSuspending()
        return rowToProgram(rows.first())
    }

    suspend fun findLatestByVendor(vendorId: UUID): LoyaltyProgram? {
        val rows = client.preparedQuery(
            "SELECT * FROM loyalty_programs WHERE vendor_id = $1 ORDER BY created_at DESC LIMIT 1"
        ).execute(Tuple.of(vendorId)).awaitSuspending()
        return rows.firstOrNull()?.let { rowToProgram(it) }
    }
}
