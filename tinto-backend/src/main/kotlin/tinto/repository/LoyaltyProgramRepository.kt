package tinto.repository

import io.smallrye.mutiny.coroutines.awaitSuspending
import io.vertx.mutiny.sqlclient.Pool
import io.vertx.mutiny.sqlclient.Row
import io.vertx.mutiny.sqlclient.SqlClient
import io.vertx.mutiny.sqlclient.Tuple
import jakarta.enterprise.context.ApplicationScoped
import tinto.model.LoyaltyProgram
import java.util.UUID

@ApplicationScoped
class LoyaltyProgramRepository(
    private val client: Pool
) {

    private fun rowToProgram(row: Row) = LoyaltyProgram(
        id = row.getUUID("id"),
        vendorId = row.getUUID("vendor_id"),
        goalCount = row.getInteger("goal_count"),
        active = row.getBoolean("is_active"),
        createdAt = row.getOffsetDateTime("created_at"),
        staticQrCooldownHours = row.getInteger("static_qr_cooldown_hours"),
    )

    suspend fun create(vendorId: UUID, goalCount: Int, staticQrCooldownHours: Int = 0, txClient: SqlClient? = null): LoyaltyProgram {
        val rows = (txClient ?: client).preparedQuery(
            "INSERT INTO loyalty_programs (vendor_id, goal_count, static_qr_cooldown_hours) VALUES ($1, $2, $3) RETURNING *"
        ).execute(Tuple.of(vendorId, goalCount, staticQrCooldownHours)).awaitSuspending()
        return rowToProgram(rows.first())
    }

    suspend fun findLatestByVendor(vendorId: UUID, txClient: SqlClient? = null): LoyaltyProgram? {
        val rows = (txClient ?: client).preparedQuery(
            "SELECT * FROM loyalty_programs WHERE vendor_id = $1 ORDER BY created_at DESC LIMIT 1"
        ).execute(Tuple.of(vendorId)).awaitSuspending()
        return rows.firstOrNull()?.let { rowToProgram(it) }
    }

    suspend fun findById(programId: UUID, txClient: SqlClient? = null): LoyaltyProgram? {
        val rows = (txClient ?: client).preparedQuery(
            "SELECT * FROM loyalty_programs WHERE id = $1"
        ).execute(Tuple.of(programId)).awaitSuspending()
        return rows.firstOrNull()?.let { rowToProgram(it) }
    }

    suspend fun findAllByVendor(vendorId: UUID, txClient: SqlClient? = null): List<LoyaltyProgram> {
        val rows = (txClient ?: client).preparedQuery(
            "SELECT * FROM loyalty_programs WHERE vendor_id = \$1 ORDER BY created_at DESC"
        ).execute(Tuple.of(vendorId)).awaitSuspending()
        return rows.map { rowToProgram(it) }
    }

    suspend fun setActive(programId: UUID, isActive: Boolean, txClient: SqlClient? = null): LoyaltyProgram? {
        val rows = (txClient ?: client).preparedQuery(
            "UPDATE loyalty_programs SET is_active = $2 WHERE id = $1 RETURNING *"
        ).execute(Tuple.of(programId, isActive)).awaitSuspending()
        return rows.firstOrNull()?.let { rowToProgram(it) }
    }

    suspend fun setCooldown(programId: UUID, cooldownHours: Int, txClient: SqlClient? = null): LoyaltyProgram? {
        val rows = (txClient ?: client).preparedQuery(
            "UPDATE loyalty_programs SET static_qr_cooldown_hours = \$2 WHERE id = \$1 RETURNING *"
        ).execute(Tuple.of(programId, cooldownHours)).awaitSuspending()
        return rows.firstOrNull()?.let { rowToProgram(it) }
    }
}
