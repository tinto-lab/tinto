package tinto.http

import io.quarkus.security.Authenticated
import jakarta.ws.rs.Consumes
import jakarta.ws.rs.POST
import jakarta.ws.rs.Path
import jakarta.ws.rs.Produces
import jakarta.ws.rs.core.Context
import jakarta.ws.rs.core.MediaType
import jakarta.ws.rs.core.Response
import jakarta.ws.rs.core.SecurityContext
import tinto.model.ReportContentRequest
import tinto.model.ReportableType
import tinto.repository.ContentReportRepository
import tinto.repository.VendorPhotoRepository
import tinto.repository.VendorRepository
import tinto.repository.VendorReviewRepository
import java.util.UUID

/**
 * User reporting of objectionable content (App Store Guideline 1.2).
 * A single report hides the reported content immediately, pending manual
 * moderation. Reports are deduped per user; reporting your own content is denied.
 */
@Path("/reports")
class ReportResource(
    private val contentReportRepository: ContentReportRepository,
    private val vendorReviewRepository: VendorReviewRepository,
    private val vendorPhotoRepository: VendorPhotoRepository,
    private val vendorRepository: VendorRepository,
) {

    @POST
    @Authenticated
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    suspend fun report(
        @Context sc: SecurityContext,
        body: ReportContentRequest,
    ): Response {
        val reporterId = UUID.fromString(sc.userPrincipal.name)

        // Validate the content exists and the reporter is not its author.
        when (body.contentType) {
            ReportableType.REVIEW -> {
                val review = vendorReviewRepository.findById(body.contentId) ?: throw contentNotFound()
                if (review.customerId == reporterId) {
                    throw cannotReportOwnContent()
                }
            }
            ReportableType.PHOTO -> {
                val photo = vendorPhotoRepository.findById(body.contentId) ?: throw contentNotFound()
                val vendor = vendorRepository.findById(photo.vendorId) ?: throw contentNotFound()
                if (vendor.ownerId == reporterId) {
                    throw cannotReportOwnContent()
                }
            }
        }

        val report = contentReportRepository.create(
            reporterId, body.contentType, body.contentId, body.reason, body.details
        )

        // One report hides the content (idempotent — runs even on a duplicate report).
        when (body.contentType) {
            ReportableType.REVIEW -> vendorReviewRepository.hide(body.contentId)
            ReportableType.PHOTO -> vendorPhotoRepository.hide(body.contentId)
        }

        // Duplicate report from the same user → idempotent success, no new row.
        return if (report == null) {
            Response.ok().build()
        } else {
            Response.status(Response.Status.CREATED).entity(report).build()
        }
    }
}
