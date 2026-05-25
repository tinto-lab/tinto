package tinto.db

import io.smallrye.mutiny.coroutines.awaitSuspending
import io.vertx.mutiny.sqlclient.Pool
import io.vertx.mutiny.sqlclient.Tuple
import jakarta.enterprise.context.ApplicationScoped
import jakarta.inject.Inject
import tinto.model.Role
import tinto.model.User

data class UpsertResult(val user: User, val isNewUser: Boolean)

@ApplicationScoped
class UserRepository {

    @Inject
    lateinit var client: Pool

    suspend fun getRoles(userId: java.util.UUID): List<String> {
        val rows = client.preparedQuery(
            "SELECT role FROM user_roles WHERE user_id = $1"
        ).execute(Tuple.of(userId)).awaitSuspending()
        return rows.map { it.getString("role") }
    }

    suspend fun findByProviderId(provider: String, providerId: String): User? {
        val rows = client.preparedQuery(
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
            userTypes = getRoles(userId),
            createdAt = row.getOffsetDateTime("created_at"),
        )
    }

    suspend fun findByEmail(email: String): User? {
        val rows = client.preparedQuery(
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
            userTypes = getRoles(userId),
            createdAt = row.getOffsetDateTime("created_at"),
        )
    }

    suspend fun findById(id: java.util.UUID): User? {
        val rows = client.preparedQuery(
            "SELECT id, email, name, provider, provider_id, created_at FROM users WHERE id = $1"
        ).execute(Tuple.of(id)).awaitSuspending()
        val row = rows.firstOrNull() ?: return null
        return User(
            id = row.getUUID("id"),
            email = row.getString("email"),
            name = row.getString("name"),
            provider = row.getString("provider"),
            providerId = row.getString("provider_id"),
            userTypes = getRoles(id),
            createdAt = row.getOffsetDateTime("created_at"),
        )
    }

    suspend fun upsert(provider: String, providerId: String, email: String, name: String?): UpsertResult {
        val rows = client.preparedQuery(
            """
            INSERT INTO users (email, name, provider, provider_id)
            VALUES ($1, $2, $3, $4)
            ON CONFLICT (provider, provider_id) DO UPDATE SET email = EXCLUDED.email
            RETURNING id, email, name, provider, provider_id, created_at, (xmax = 0) AS is_new_user
            """.trimIndent()
        ).execute(Tuple.of(email, name, provider, providerId)).awaitSuspending()
        val row = rows.first()
        val userId = row.getUUID("id")
        val isNewUser = row.getBoolean("is_new_user")

        if (isNewUser) {
            client.preparedQuery(
                "INSERT INTO user_roles (user_id, role) VALUES ($1, $2)"
            ).execute(Tuple.of(userId, Role.CUSTOMER.name)).awaitSuspending()
        }

        return UpsertResult(
            user = User(
                id = userId,
                email = row.getString("email"),
                name = row.getString("name"),
                provider = row.getString("provider"),
                providerId = row.getString("provider_id"),
                userTypes = getRoles(userId),
                createdAt = row.getOffsetDateTime("created_at"),
            ),
            isNewUser = isNewUser,
        )
    }

    suspend fun addRole(userId: java.util.UUID, role: Role) {
        client.preparedQuery(
            "INSERT INTO user_roles (user_id, role) VALUES ($1, $2) ON CONFLICT DO NOTHING"
        ).execute(Tuple.of(userId, role.name)).awaitSuspending()
    }

    suspend fun removeRole(userId: java.util.UUID, role: Role): Boolean {
        val rows = client.preparedQuery(
            """
            DELETE FROM user_roles
            WHERE user_id = $1 AND role = $2
              AND (SELECT COUNT(*) FROM user_roles WHERE user_id = $1) > 1
            RETURNING user_id
            """.trimIndent()
        ).execute(Tuple.of(userId, role.name)).awaitSuspending()
        return rows.rowCount() > 0
    }
}
