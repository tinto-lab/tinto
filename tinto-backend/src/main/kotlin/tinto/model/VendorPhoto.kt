package tinto.model

import java.time.OffsetDateTime
import java.util.UUID

data class VendorPhoto(
    val id: UUID,
    val vendorId: UUID,
    val storageKey: String,
    val url: String,
    val contentType: String,
    val fileSize: Long,
    val createdAt: OffsetDateTime,
    val hiddenAt: OffsetDateTime? = null,
)
