package tinto.http

import io.quarkus.security.Authenticated
import jakarta.inject.Inject
import jakarta.ws.rs.BadRequestException
import jakarta.ws.rs.Consumes
import jakarta.ws.rs.ForbiddenException
import jakarta.ws.rs.GET
import jakarta.ws.rs.NotFoundException
import jakarta.ws.rs.PATCH
import jakarta.ws.rs.POST
import jakarta.ws.rs.Path
import jakarta.ws.rs.PathParam
import jakarta.ws.rs.Produces
import jakarta.ws.rs.QueryParam
import jakarta.ws.rs.core.Context
import jakarta.ws.rs.core.MediaType
import jakarta.ws.rs.core.SecurityContext
import tinto.db.LoyaltyCardRepository
import tinto.db.LoyaltyProgramRepository
import tinto.db.VendorRepository
import tinto.model.LoyaltyCard
import tinto.model.LoyaltyCardStatus
import tinto.model.LoyaltyProgram
import tinto.model.ProgramStats
import java.util.UUID

@Path("/loyalty")
class LoyaltyResource {

    @Inject
    lateinit var loyaltyProgramRepository: LoyaltyProgramRepository

    @Inject
    lateinit var loyaltyCardRepository: LoyaltyCardRepository

    @Inject
    lateinit var vendorRepository: VendorRepository

    @POST
    @Authenticated
    @Path("programs")
    @Produces(MediaType.APPLICATION_JSON)
    suspend fun createProgram(
        @Context sc: SecurityContext,
        body: CreateProgramRequest,
    ): LoyaltyProgram {
        val userId = UUID.fromString(sc.userPrincipal.name)
        val vendor = vendorRepository.findById(body.vendorId) ?: throw NotFoundException()
        if (vendor.ownerId != userId) throw ForbiddenException()
        return loyaltyProgramRepository.create(body.vendorId, body.goalCount)
    }

    @GET
    @Path("programs/{vendorId}")
    @Produces(MediaType.APPLICATION_JSON)
    suspend fun getProgram(@PathParam("vendorId") vendorId: UUID): LoyaltyProgram {
        return loyaltyProgramRepository.findLatestByVendor(vendorId) ?: throw NotFoundException()
    }

    @GET
    @Authenticated
    @Path("cards/mine")
    @Produces(MediaType.APPLICATION_JSON)
    suspend fun getMyCards(
        @Context sc: SecurityContext,
        @QueryParam("vendorId") vendorId: UUID?,
        @QueryParam("status") statusParams: List<String>,
    ): List<LoyaltyCard> {
        val customerId = UUID.fromString(sc.userPrincipal.name)
        val validNames = LoyaltyCardStatus.values().map { it.name }.toSet()
        val invalid = statusParams.filter { it !in validNames }
        if (invalid.isNotEmpty()) throw BadRequestException(
            "Invalid status value(s): ${invalid.joinToString { "'$it'" }}. Valid values are: ${validNames.joinToString()}"
        )
        val statuses = statusParams.map { LoyaltyCardStatus.valueOf(it) }.toSet().ifEmpty { null }
        return if (vendorId != null)
            loyaltyCardRepository.findByCustomerAndVendor(customerId, vendorId, statuses)
        else
            loyaltyCardRepository.findByCustomer(customerId, statuses)
    }

    @POST
    @Authenticated
    @Path("cards/{cardId}/redeem")
    @Produces(MediaType.APPLICATION_JSON)
    suspend fun redeemCard(
        @PathParam("cardId") cardId: UUID,
        @Context sc: SecurityContext,
    ): LoyaltyCard {
        val customerId = UUID.fromString(sc.userPrincipal.name)
        val card = loyaltyCardRepository.findById(cardId) ?: throw NotFoundException()
        if (card.customerId != customerId) throw ForbiddenException()
        if (card.status != LoyaltyCardStatus.redeemable) throw BadRequestException("Card is not redeemable")
        return loyaltyCardRepository.updateStatus(cardId, "redeemed")
    }

    @PATCH
    @Authenticated
    @Path("programs/{programId}")
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    suspend fun setProgramActive(
        @PathParam("programId") programId: UUID,
        @Context sc: SecurityContext,
        body: SetProgramActiveRequest,
    ): LoyaltyProgram {
        val userId = UUID.fromString(sc.userPrincipal.name)
        val program = loyaltyProgramRepository.findById(programId) ?: throw NotFoundException()
        val vendor = vendorRepository.findById(program.vendorId) ?: throw NotFoundException()
        if (vendor.ownerId != userId) throw ForbiddenException()
        return loyaltyProgramRepository.setActive(programId, body.active) ?: throw NotFoundException()
    }

    @GET
    @Authenticated
    @Path("programs/{vendorId}/all")
    @Produces(MediaType.APPLICATION_JSON)
    suspend fun listPrograms(
        @PathParam("vendorId") vendorId: UUID,
        @Context sc: SecurityContext,
    ): List<LoyaltyProgram> {
        val userId = UUID.fromString(sc.userPrincipal.name)
        val vendor = vendorRepository.findById(vendorId) ?: throw NotFoundException()
        if (vendor.ownerId != userId) throw ForbiddenException()
        return loyaltyProgramRepository.findAllByVendor(vendorId)
    }

    @GET
    @Authenticated
    @Path("programs/{programId}/stats")
    @Produces(MediaType.APPLICATION_JSON)
    suspend fun getProgramStats(
        @PathParam("programId") programId: UUID,
        @Context sc: SecurityContext,
    ): ProgramStats {
        val userId = UUID.fromString(sc.userPrincipal.name)
        val program = loyaltyProgramRepository.findById(programId) ?: throw NotFoundException()
        val vendor = vendorRepository.findById(program.vendorId) ?: throw NotFoundException()
        if (vendor.ownerId != userId) throw ForbiddenException()
        return loyaltyCardRepository.countByVendorAndProgram(program.vendorId, programId)
    }
}

data class CreateProgramRequest(val vendorId: UUID, val goalCount: Int)
data class SetProgramActiveRequest(val active: Boolean)
