package tinto.http

import io.quarkus.security.Authenticated
import jakarta.ws.rs.BadRequestException
import jakarta.ws.rs.GET
import jakarta.ws.rs.NotFoundException
import jakarta.ws.rs.POST
import jakarta.ws.rs.Path
import jakarta.ws.rs.PathParam
import jakarta.ws.rs.Produces
import jakarta.ws.rs.core.Context
import jakarta.ws.rs.core.MediaType
import jakarta.ws.rs.core.Response
import jakarta.ws.rs.core.SecurityContext
import tinto.repository.VendorReviewRepository
import tinto.repository.VendorRepository
import tinto.repository.UserRepository
import tinto.model.CreateReviewRequest
import tinto.model.ReviewSummary
import tinto.model.VendorReview
import java.util.UUID

@Path("/vendors/{vendorId}/reviews")
class VendorReviewResource(
    private val vendorReviewRepository: VendorReviewRepository,
    private val vendorRepository: VendorRepository,
    private val userRepository: UserRepository,
) {

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    suspend fun listReviews(@PathParam("vendorId") vendorId: UUID): List<VendorReview> {
        vendorRepository.findById(vendorId) ?: throw NotFoundException()
        return vendorReviewRepository.findByVendor(vendorId)
    }

    @GET
    @Path("summary")
    @Produces(MediaType.APPLICATION_JSON)
    suspend fun getReviewSummary(@PathParam("vendorId") vendorId: UUID): ReviewSummary {
        vendorRepository.findById(vendorId) ?: throw NotFoundException()
        return vendorReviewRepository.getSummary(vendorId)
    }

    @POST
    @Authenticated
    @Produces(MediaType.APPLICATION_JSON)
    suspend fun createReview(
        @PathParam("vendorId") vendorId: UUID,
        @Context sc: SecurityContext,
        body: CreateReviewRequest,
    ): Response {
        vendorRepository.findById(vendorId) ?: throw NotFoundException()
        if (body.rating < 1 || body.rating > 5) throw BadRequestException("Rating must be between 1 and 5")
        val customerId = UUID.fromString(sc.userPrincipal.name)
        val user = userRepository.findById(customerId) ?: throw NotFoundException()
        val reviewerName = user.name ?: throw BadRequestException("Display name must be set before submitting a review")
        val review = vendorReviewRepository.create(vendorId, customerId, reviewerName, body.rating, body.comment)
        return Response.status(Response.Status.CREATED).entity(review).build()
    }
}
