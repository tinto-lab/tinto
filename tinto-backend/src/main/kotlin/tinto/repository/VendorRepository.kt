package tinto.repository

import io.smallrye.mutiny.coroutines.awaitSuspending
import io.vertx.mutiny.sqlclient.Pool
import io.vertx.mutiny.sqlclient.Row
import io.vertx.mutiny.sqlclient.Tuple
import jakarta.enterprise.context.ApplicationScoped
import tinto.model.Vendor
import java.util.UUID

@ApplicationScoped
class VendorRepository(
    private val client: Pool
) {

    private fun rowToVendor(row: Row) = Vendor(
        id = row.getUUID("id"),
        name = row.getString("name"),
        instagramUrl = row.getString("instagram_url"),
        email = row.getString("email"),
        phoneNumber = row.getString("phone_number"),
        latitude = row.getDouble("latitude"),
        longitude = row.getDouble("longitude"),
        country = row.getString("country"),
        address = row.getString("address"),
        createdAt = row.getOffsetDateTime("created_at"),
        hasActiveLoyaltyProgram = row.getBoolean("has_active_loyalty_program"),
        staticQrEnabled = row.getBoolean("static_qr_enabled"),
    )

    private val selectWithLoyalty = """
        SELECT v.id, v.name, v.instagram_url, v.email, v.phone_number,
               v.latitude, v.longitude, v.country, v.address, v.created_at,
               v.static_qr_enabled,
               EXISTS(SELECT 1 FROM loyalty_programs lp WHERE lp.vendor_id = v.id AND lp.is_active = true) AS has_active_loyalty_program
        FROM vendors v
    """.trimIndent()

    suspend fun findAll(): List<Vendor> {
        val rows = client.preparedQuery(
            "$selectWithLoyalty ORDER BY v.created_at"
        ).execute().awaitSuspending()
        return rows.map { rowToVendor(it) }
    }

    suspend fun findByOwner(userId: UUID): List<Vendor> {
        val rows = client.preparedQuery(
            "$selectWithLoyalty JOIN vendor_owners vo ON vo.vendor_id = v.id WHERE vo.user_id = \$1 ORDER BY v.created_at"
        ).execute(Tuple.of(userId)).awaitSuspending()
        return rows.map { rowToVendor(it) }
    }

    suspend fun addOwner(vendorId: UUID, userId: UUID) {
        client.preparedQuery(
            "INSERT INTO vendor_owners (vendor_id, user_id) VALUES (\$1, \$2) ON CONFLICT DO NOTHING"
        ).execute(Tuple.of(vendorId, userId)).awaitSuspending()
    }

    suspend fun isOwner(vendorId: UUID, userId: UUID): Boolean {
        val rows = client.preparedQuery(
            "SELECT EXISTS(SELECT 1 FROM vendor_owners WHERE vendor_id = \$1 AND user_id = \$2) AS is_owner"
        ).execute(Tuple.of(vendorId, userId)).awaitSuspending()
        return rows.first().getBoolean("is_owner")
    }

    suspend fun findByNameContaining(name: String): List<Vendor> {
        val rows = client.preparedQuery(
            "$selectWithLoyalty WHERE v.name ILIKE \$1 ORDER BY v.created_at"
        ).execute(Tuple.of("%$name%")).awaitSuspending()
        return rows.map { rowToVendor(it) }
    }

    suspend fun save(
        name: String,
        latitude: Double,
        longitude: Double,
        country: String,
        address: String,
        instagramUrl: String? = null,
        email: String? = null,
        phoneNumber: String? = null,
    ): Vendor {
        val rows = client.preparedQuery(
            """
            INSERT INTO vendors (name, instagram_url, email, phone_number, latitude, longitude, country, address)
            VALUES ($1, $2, $3, $4, $5, $6, $7, $8)
            RETURNING *, false AS has_active_loyalty_program
            """.trimIndent()
        ).execute(Tuple.from(listOf(name, instagramUrl, email, phoneNumber, latitude, longitude, country, address)))
            .awaitSuspending()
        return rowToVendor(rows.first())
    }

    suspend fun update(
        id: UUID,
        name: String,
        latitude: Double? = null,
        longitude: Double? = null,
        country: String? = null,
        address: String? = null,
        instagramUrl: String? = null,
        email: String? = null,
        phoneNumber: String? = null,
    ): Vendor? {
        val rows = client.preparedQuery(
            """
            UPDATE vendors
            SET name=$2, instagram_url=$3, email=$4, phone_number=$5,
                latitude=COALESCE($6, latitude), longitude=COALESCE($7, longitude),
                country=COALESCE($8, country), address=COALESCE($9, address)
            WHERE id=$1
            RETURNING *, false AS has_active_loyalty_program
            """.trimIndent()
        ).execute(Tuple.from(listOf(id, name, instagramUrl, email, phoneNumber, latitude, longitude, country, address)))
            .awaitSuspending()
        return rows.firstOrNull()?.let { rowToVendor(it) }
    }

    suspend fun findById(id: UUID): Vendor? {
        val rows = client.preparedQuery(
            "$selectWithLoyalty WHERE v.id = \$1"
        ).execute(Tuple.of(id)).awaitSuspending()
        return rows.firstOrNull()?.let { rowToVendor(it) }
    }

    suspend fun setStaticQrEnabled(id: UUID, enabled: Boolean): Vendor? {
        val rows = client.preparedQuery(
            """
            UPDATE vendors SET static_qr_enabled = $2 WHERE id = $1
            RETURNING *, false AS has_active_loyalty_program
            """.trimIndent()
        ).execute(Tuple.of(id, enabled)).awaitSuspending()
        return rows.firstOrNull()?.let { rowToVendor(it) }
    }

    suspend fun count(): Long {
        val rows = client.preparedQuery("SELECT COUNT(*) AS cnt FROM vendors").execute().awaitSuspending()
        return rows.first().getLong("cnt")
    }
}
