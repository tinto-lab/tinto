package tinto.repository

import io.smallrye.mutiny.coroutines.awaitSuspending
import io.vertx.mutiny.sqlclient.Pool
import io.vertx.mutiny.sqlclient.SqlClient
import io.vertx.mutiny.sqlclient.Tuple
import io.vertx.pgclient.PgException
import jakarta.enterprise.context.ApplicationScoped
import tinto.http.alreadyUsed
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.util.UUID

@ApplicationScoped
class CheckInRepository(
    private val client: Pool
) {

    suspend fun insert(userId: UUID, cafeId: String, jti: String, expiresAt: Instant, txClient: SqlClient? = null) {
        try {
            (txClient ?: client).preparedQuery(
                "INSERT INTO check_ins (user_id, cafe_id, qr_jti, expires_at) VALUES ($1, $2, $3, $4)"
            ).execute(
                Tuple.of(userId, cafeId, jti, OffsetDateTime.ofInstant(expiresAt, ZoneOffset.UTC))
            ).awaitSuspending()
        } catch (e: PgException) {
            if (e.sqlState == "23505") throw alreadyUsed()
            throw e
        }
    }
}
