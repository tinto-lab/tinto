package tinto.db

import io.smallrye.mutiny.coroutines.awaitSuspending
import io.vertx.mutiny.sqlclient.Pool
import io.vertx.mutiny.sqlclient.Tuple
import jakarta.enterprise.context.ApplicationScoped
import jakarta.inject.Inject
import tinto.model.Vendor
import java.util.UUID

@ApplicationScoped
class VendorRepository {

    @Inject
    lateinit var client: Pool

    private fun rowToVendor(row: io.vertx.mutiny.sqlclient.Row) = Vendor(
        id = row.getUUID("id"),
        ownerId = row.getUUID("owner_id"),
        name = row.getString("name"),
        instagramUrl = row.getString("instagram_url"),
        email = row.getString("email"),
        phoneNumber = row.getString("phone_number"),
        latitude = row.getDouble("latitude"),
        longitude = row.getDouble("longitude"),
        country = row.getString("country"),
        address = row.getString("address"),
        createdAt = row.getOffsetDateTime("created_at"),
    )

    suspend fun findAll(): List<Vendor> {
        val rows = client.preparedQuery(
            "SELECT id, owner_id, name, instagram_url, email, phone_number, latitude, longitude, country, address, created_at FROM vendors ORDER BY created_at"
        ).execute().awaitSuspending()
        return rows.map { rowToVendor(it) }
    }

    suspend fun findByOwner(ownerId: UUID): List<Vendor> {
        val rows = client.preparedQuery(
            "SELECT id, owner_id, name, instagram_url, email, phone_number, latitude, longitude, country, address, created_at FROM vendors WHERE owner_id = $1 ORDER BY created_at"
        ).execute(Tuple.of(ownerId)).awaitSuspending()
        return rows.map { rowToVendor(it) }
    }

    suspend fun findByNameContaining(name: String): List<Vendor> {
        val rows = client.preparedQuery(
            "SELECT id, owner_id, name, instagram_url, email, phone_number, latitude, longitude, country, address, created_at FROM vendors WHERE name ILIKE $1 ORDER BY created_at"
        ).execute(Tuple.of("%$name%")).awaitSuspending()
        return rows.map { rowToVendor(it) }
    }

    suspend fun save(
        ownerId: UUID,
        name: String,
        instagramUrl: String? = null,
        email: String? = null,
        phoneNumber: String? = null,
        latitude: Double? = null,
        longitude: Double? = null,
        country: String? = null,
        address: String? = null,
    ): Vendor {
        val rows = client.preparedQuery(
            """
            INSERT INTO vendors (owner_id, name, instagram_url, email, phone_number, latitude, longitude, country, address)
            VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9)
            RETURNING id, owner_id, name, instagram_url, email, phone_number, latitude, longitude, country, address, created_at
            """.trimIndent()
        ).execute(Tuple.from(listOf(ownerId, name, instagramUrl, email, phoneNumber, latitude, longitude, country, address)))
            .awaitSuspending()
        return rowToVendor(rows.first())
    }

    suspend fun update(
        id: UUID,
        name: String,
        instagramUrl: String? = null,
        email: String? = null,
        phoneNumber: String? = null,
        latitude: Double? = null,
        longitude: Double? = null,
        country: String? = null,
        address: String? = null,
    ): Vendor? {
        val rows = client.preparedQuery(
            """
            UPDATE vendors
            SET name=$2, instagram_url=$3, email=$4, phone_number=$5,
                latitude=$6, longitude=$7, country=$8, address=$9
            WHERE id=$1
            RETURNING id, owner_id, name, instagram_url, email, phone_number, latitude, longitude, country, address, created_at
            """.trimIndent()
        ).execute(Tuple.from(listOf(id, name, instagramUrl, email, phoneNumber, latitude, longitude, country, address)))
            .awaitSuspending()
        return rows.firstOrNull()?.let { rowToVendor(it) }
    }

    suspend fun findById(id: UUID): Vendor? {
        val rows = client.preparedQuery(
            "SELECT id, owner_id, name, instagram_url, email, phone_number, latitude, longitude, country, address, created_at FROM vendors WHERE id = $1"
        ).execute(Tuple.of(id)).awaitSuspending()
        return rows.firstOrNull()?.let { rowToVendor(it) }
    }

    suspend fun count(): Long {
        val rows = client.preparedQuery("SELECT COUNT(*) AS cnt FROM vendors").execute().awaitSuspending()
        return rows.first().getLong("cnt")
    }
}
