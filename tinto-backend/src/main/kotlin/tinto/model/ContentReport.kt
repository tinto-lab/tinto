package tinto.model

import java.time.OffsetDateTime
import java.util.UUID

enum class ReportableType {
    REVIEW,
    PHOTO,
}

enum class ReportReason {
    SPAM,
    HARASSMENT,
    HATE,
    SEXUAL,
    VIOLENCE,
    OFF_TOPIC,
    OTHER,
}

data class ContentReport(
    val id: UUID,
    val reporterUserId: UUID,
    val contentType: ReportableType,
    val contentId: UUID,
    val reason: ReportReason,
    val details: String?,
    val createdAt: OffsetDateTime,
)

data class ReportContentRequest(
    val contentType: ReportableType,
    val contentId: UUID,
    val reason: ReportReason,
    val details: String? = null,
)
