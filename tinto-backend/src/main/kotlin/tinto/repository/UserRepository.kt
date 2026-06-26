package tinto.repository

import io.smallrye.mutiny.coroutines.awaitSuspending
import io.vertx.mutiny.sqlclient.Pool
import io.vertx.mutiny.sqlclient.SqlClient
import io.vertx.mutiny.sqlclient.Tuple
import jakarta.enterprise.context.ApplicationScoped
import tinto.model.Role
import tinto.model.User
import java.util.UUID

data class UpsertResult(val user: User, val isNewUser: Boolean)

@ApplicationScoped
class UserRepository(
    private val client: Pool
) {

    suspend fun getRoles(userId: UUID, txClient: SqlClient? = null): List<Role> {
        val rows = (txClient ?: client).preparedQuery(
            "SELECT role FROM user_roles WHERE user_id = $1"
        ).execute(Tuple.of(userId)).awaitSuspending()
        return rows.map { Role.valueOf(it.getString("role")) }
    }

    suspend fun findByProviderId(provider: String, providerId: String, txClient: SqlClient? = null): User? {
        val rows = (txClient ?: client).preparedQuery(
            "SELECT id, email, name, provider, provider_id, created_at FROM users WHERE provider = $1 AND provider_id = $2"
        ).execute(Tuple.of(provider, providerId)).awaitSuspending()
        val row = rows.firstOrNull() ?: return null
        val userId = row.getUUID("id")
        return User(
            id = userId,
            email = row.getString("email"),
            name = row.getString("name"),
            provider = row.getString("provider"),
            providerId = row.getString("provider_id"),
            roles = getRoles(userId, txClient),
            createdAt = row.getOffsetDateTime("created_at"),
        )
    }

    suspend fun findByEmail(email: String, txClient: SqlClient? = null): User? {
        val rows = (txClient ?: client).preparedQuery(
            "SELECT id, email, name, provider, provider_id, created_at FROM users WHERE email = $1 LIMIT 1"
        ).execute(Tuple.of(email)).awaitSuspending()
        val row = rows.firstOrNull() ?: return null
        val userId = row.getUUID("id")
        return User(
            id = userId,
            email = row.getString("email"),
            name = row.getString("name"),
            provider = row.getString("provider"),
            providerId = row.getString("provider_id"),
            roles = getRoles(userId, txClient),
            createdAt = row.getOffsetDateTime("created_at"),
        )
    }

    suspend fun findById(id: UUID, txClient: SqlClient? = null): User? {
        val rows = (txClient ?: client).preparedQuery(
            "SELECT id, email, name, provider, provider_id, created_at FROM users WHERE id = $1"
        ).execute(Tuple.of(id)).awaitSuspending()
        val row = rows.firstOrNull() ?: return null
        return User(
            id = row.getUUID("id"),
            email = row.getString("email"),
            name = row.getString("name"),
            provider = row.getString("provider"),
            providerId = row.getString("provider_id"),
            roles = getRoles(id, txClient),
            createdAt = row.getOffsetDateTime("created_at"),
        )
    }

    suspend fun updateName(userId: UUID, name: String, txClient: SqlClient? = null) {
        (txClient ?: client).preparedQuery(
            "UPDATE users SET name = $1 WHERE id = $2"
        ).execute(Tuple.of(name, userId)).awaitSuspending()
    }

    suspend fun upsert(provider: String, providerId: String, email: String): UpsertResult {
        return client.withTransaction { conn ->
            conn.preparedQuery(
                """
                INSERT INTO users (email, provider, provider_id)
                VALUES ($1, $2, $3)
                ON CONFLICT (provider, provider_id) DO UPDATE SET email = EXCLUDED.email
                RETURNING id, email, name, provider, provider_id, created_at, (xmax = 0) AS is_new_user
                """.trimIndent()
            ).execute(Tuple.of(email, provider, providerId))
            .chain { rows ->
                val row = rows.first()
                val userId = row.getUUID("id")
                val isNewUser = row.getBoolean("is_new_user")

                // A brand-new account simply has no role rows yet, so the
                // same query handles both cases (customer is the implicit baseline).
                conn.preparedQuery(
                    "SELECT role FROM user_roles WHERE user_id = $1"
                ).execute(Tuple.of(userId))
                .map { roleRows ->
                    UpsertResult(
                        user = User(
                            id = userId,
                            email = row.getString("email"),
                            name = row.getString("name"),
                            provider = row.getString("provider"),
                            providerId = row.getString("provider_id"),
                            roles = roleRows.map { Role.valueOf(it.getString("role")) },
                            createdAt = row.getOffsetDateTime("created_at"),
                        ),
                        isNewUser = isNewUser,
                    )
                }
            }
        }.awaitSuspending()
    }

    suspend fun addRole(userId: UUID, role: Role, txClient: SqlClient? = null) {
        (txClient ?: client).preparedQuery(
            "INSERT INTO user_roles (user_id, role) VALUES ($1, $2) ON CONFLICT DO NOTHING"
        ).execute(Tuple.of(userId, role.name)).awaitSuspending()
    }

    suspend fun removeRole(userId: UUID, role: Role, txClient: SqlClient? = null): Boolean {
        val rows = (txClient ?: client).preparedQuery(
            "DELETE FROM user_roles WHERE user_id = $1 AND role = $2 RETURNING user_id"
        ).execute(Tuple.of(userId, role.name)).awaitSuspending()
        return rows.rowCount() > 0
    }

    suspend fun delete(userId: UUID, txClient: SqlClient? = null) {
        (txClient ?: client).preparedQuery("DELETE FROM users WHERE id = $1")
            .execute(Tuple.of(userId)).awaitSuspending()
    }
}
