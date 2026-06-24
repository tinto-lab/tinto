package tinto.repository

import io.smallrye.mutiny.coroutines.awaitSuspending
import io.vertx.mutiny.sqlclient.Pool
import io.vertx.mutiny.sqlclient.Row
import io.vertx.mutiny.sqlclient.Tuple
import jakarta.enterprise.context.ApplicationScoped
import tinto.model.VendorPhoto
import java.util.UUID

@ApplicationScoped
class VendorPhotoRepository(
    private val client: Pool
) {

    private fun rowToPhoto(row: Row) = VendorPhoto(
        id = row.getUUID("id"),
        vendorId = row.getUUID("vendor_id"),
        storageKey = row.getString("storage_key"),
        url = row.getString("url"),
        contentType = row.getString("content_type"),
        fileSize = row.getLong("file_size"),
        createdAt = row.getOffsetDateTime("created_at"),
        hiddenAt = row.getOffsetDateTime("hidden_at"),
    )

    suspend fun findByVendor(vendorId: UUID): List<VendorPhoto> {
        val rows = client.preparedQuery(
            "SELECT id, vendor_id, storage_key, url, content_type, file_size, created_at, hidden_at FROM vendor_photos WHERE vendor_id = \$1 AND hidden_at IS NULL ORDER BY created_at"
        ).execute(Tuple.of(vendorId)).awaitSuspending()
        return rows.map { rowToPhoto(it) }
    }

    suspend fun findById(id: UUID): VendorPhoto? {
        val rows = client.preparedQuery(
            "SELECT id, vendor_id, storage_key, url, content_type, file_size, created_at, hidden_at FROM vendor_photos WHERE id = \$1"
        ).execute(Tuple.of(id)).awaitSuspending()
        return rows.firstOrNull()?.let { rowToPhoto(it) }
    }

    /** Hides a photo (idempotent). Returns true if a row was hidden by this call. */
    suspend fun hide(id: UUID): Boolean {
        val rows = client.preparedQuery(
            "UPDATE vendor_photos SET hidden_at = now() WHERE id = \$1 AND hidden_at IS NULL"
        ).execute(Tuple.of(id)).awaitSuspending()
        return rows.rowCount() > 0
    }

    suspend fun save(
        vendorId: UUID,
        storageKey: String,
        url: String,
        contentType: String,
        fileSize: Long,
    ): VendorPhoto {
        val rows = client.preparedQuery(
            """
            INSERT INTO vendor_photos (vendor_id, storage_key, url, content_type, file_size)
            VALUES (${'$'}1, ${'$'}2, ${'$'}3, ${'$'}4, ${'$'}5)
            RETURNING id, vendor_id, storage_key, url, content_type, file_size, created_at, hidden_at
            """.trimIndent()
        ).execute(Tuple.of(vendorId, storageKey, url, contentType, fileSize)).awaitSuspending()
        return rowToPhoto(rows.first())
    }

    suspend fun update(
        id: UUID,
        storageKey: String,
        url: String,
        contentType: String,
        fileSize: Long,
    ): VendorPhoto? {
        val rows = client.preparedQuery(
            """
            UPDATE vendor_photos
            SET storage_key=${'$'}2, url=${'$'}3, content_type=${'$'}4, file_size=${'$'}5
            WHERE id=${'$'}1
            RETURNING id, vendor_id, storage_key, url, content_type, file_size, created_at, hidden_at
            """.trimIndent()
        ).execute(Tuple.of(id, storageKey, url, contentType, fileSize)).awaitSuspending()
        return rows.firstOrNull()?.let { rowToPhoto(it) }
    }

    suspend fun delete(id: UUID) {
        client.preparedQuery("DELETE FROM vendor_photos WHERE id = \$1")
            .execute(Tuple.of(id)).awaitSuspending()
    }
}
