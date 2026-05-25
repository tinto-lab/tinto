package tinto.db

import io.smallrye.mutiny.coroutines.awaitSuspending
import io.vertx.mutiny.sqlclient.Pool
import io.vertx.mutiny.sqlclient.Tuple
import jakarta.enterprise.context.ApplicationScoped
import jakarta.inject.Inject
import tinto.model.User

data class UpsertResult(val user: User, val isNewUser: Boolean)

@ApplicationScoped
class UserRepository {

    @Inject
    lateinit var client: Pool

    suspend fun findByProviderId(provider: String, providerId: String): User? {
        val rows = client.preparedQuery(
            "SELECT id, email, name, provider, provider_id, user_type, created_at FROM users WHERE provider = $1 AND provider_id = $2"
        ).execute(Tuple.of(provider, providerId)).awaitSuspending()
        return rows.firstOrNull()?.let { row ->
            User(
                id = row.getUUID("id"),
                email = row.getString("email"),
                name = row.getString("name"),
                provider = row.getString("provider"),
                providerId = row.getString("provider_id"),
                userType = row.getString("user_type"),
                createdAt = row.getOffsetDateTime("created_at"),
            )
        }
    }

    suspend fun upsert(provider: String, providerId: String, email: String, name: String?, userType: String): UpsertResult {
        val rows = client.preparedQuery(
            """
            INSERT INTO users (email, name, provider, provider_id, user_type)
            VALUES ($1, $2, $3, $4, $5)
            ON CONFLICT (provider, provider_id) DO UPDATE SET email = EXCLUDED.email, user_type = EXCLUDED.user_type
            RETURNING id, email, name, provider, provider_id, user_type, created_at, (xmax = 0) AS is_new_user
            """.trimIndent()
        ).execute(Tuple.of(email, name, provider, providerId, userType)).awaitSuspending()
        val row = rows.first()
        return UpsertResult(
            user = User(
                id = row.getUUID("id"),
                email = row.getString("email"),
                name = row.getString("name"),
                provider = row.getString("provider"),
                providerId = row.getString("provider_id"),
                userType = row.getString("user_type"),
                createdAt = row.getOffsetDateTime("created_at"),
            ),
            isNewUser = row.getBoolean("is_new_user"),
        )
    }
}
