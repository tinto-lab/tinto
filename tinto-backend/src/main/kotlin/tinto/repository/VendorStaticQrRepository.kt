package tinto.repository

import io.smallrye.mutiny.coroutines.awaitSuspending
import io.vertx.mutiny.sqlclient.Pool
import io.vertx.mutiny.sqlclient.SqlClient
import io.vertx.mutiny.sqlclient.Tuple
import jakarta.enterprise.context.ApplicationScoped
import java.util.UUID

@ApplicationScoped
class VendorStaticQrRepository(
    private val client: Pool
) {

    suspend fun findJti(vendorId: UUID, txClient: SqlClient? = null): String? {
        val rows = (txClient ?: client).preparedQuery(
            "SELECT jti FROM vendor_static_qr WHERE vendor_id = \$1"
        ).execute(Tuple.of(vendorId)).awaitSuspending()
        return rows.firstOrNull()?.getString("jti")
    }

    suspend fun upsert(vendorId: UUID, jti: String, txClient: SqlClient? = null) {
        (txClient ?: client).preparedQuery(
            """
            INSERT INTO vendor_static_qr (vendor_id, jti)
            VALUES ($1, $2)
            ON CONFLICT (vendor_id) DO UPDATE SET jti = $2, created_at = now()
            """.trimIndent()
        ).execute(Tuple.of(vendorId, jti)).awaitSuspending()
    }

    suspend fun delete(vendorId: UUID, txClient: SqlClient? = null) {
        (txClient ?: client).preparedQuery(
            "DELETE FROM vendor_static_qr WHERE vendor_id = \$1"
        ).execute(Tuple.of(vendorId)).awaitSuspending()
    }
}
