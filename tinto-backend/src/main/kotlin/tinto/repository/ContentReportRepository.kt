package tinto.repository

import io.smallrye.mutiny.coroutines.awaitSuspending
import io.vertx.mutiny.sqlclient.Pool
import io.vertx.mutiny.sqlclient.Row
import io.vertx.mutiny.sqlclient.Tuple
import jakarta.enterprise.context.ApplicationScoped
import tinto.model.ContentReport
import tinto.model.ReportReason
import tinto.model.ReportableType
import java.util.UUID

@ApplicationScoped
class ContentReportRepository(
    private val client: Pool
) {

    private fun rowToReport(row: Row) = ContentReport(
        id = row.getUUID("id"),
        reporterUserId = row.getUUID("reporter_user_id"),
        contentType = ReportableType.valueOf(row.getString("content_type").uppercase()),
        contentId = row.getUUID("content_id"),
        reason = ReportReason.valueOf(row.getString("reason")),
        details = row.getString("details"),
        createdAt = row.getOffsetDateTime("created_at"),
    )

    /**
     * Records a report. Returns the created report, or null if this user has
     * already reported this content (idempotent dedupe via the unique index).
     */
    suspend fun create(
        reporterUserId: UUID,
        contentType: ReportableType,
        contentId: UUID,
        reason: ReportReason,
        details: String?,
    ): ContentReport? {
        val rows = client.preparedQuery(
            """
            INSERT INTO content_reports (reporter_user_id, content_type, content_id, reason, details)
            VALUES ($1, $2, $3, $4, $5)
            ON CONFLICT (reporter_user_id, content_type, content_id) DO NOTHING
            RETURNING id, reporter_user_id, content_type, content_id, reason, details, created_at
            """.trimIndent()
        ).execute(
            Tuple.of(reporterUserId, contentType.name.lowercase(), contentId, reason.name, details)
        ).awaitSuspending()
        return rows.firstOrNull()?.let { rowToReport(it) }
    }
}
