package tinto.http

import io.quarkus.security.Authenticated
import io.smallrye.jwt.build.Jwt
import jakarta.inject.Inject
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
import tinto.db.VendorRepository
import tinto.model.Vendor
import java.time.Duration
import java.util.UUID

@Path("/vendors")
class VendorResource {

    @Inject
    lateinit var vendorRepository: VendorRepository

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    suspend fun listVendors(
        @QueryParam("name") name: String?
    ): List<Vendor> =
        if (name.isNullOrBlank()) vendorRepository.findAll()
        else vendorRepository.findByNameContaining(name)

    @GET
    @Path("{id}")
    @Produces(MediaType.APPLICATION_JSON)
    suspend fun getVendor(@PathParam("id") id: UUID): Vendor {
        return vendorRepository.findById(id) ?: throw NotFoundException()
    }

    @GET
    @Authenticated
    @Path("mine")
    @Produces(MediaType.APPLICATION_JSON)
    suspend fun getMyVendors(@Context sc: SecurityContext): List<Vendor> {
        val userId = UUID.fromString(sc.userPrincipal.name)
        return vendorRepository.findByOwner(userId)
    }

    @GET
    @Authenticated
    @Path("{id}/qr-token")
    @Produces(MediaType.APPLICATION_JSON)
    suspend fun getQrToken(
        @PathParam("id") id: UUID,
        @Context sc: SecurityContext,
    ): QrTokenResponse {
        val userId = UUID.fromString(sc.userPrincipal.name)
        val vendor = vendorRepository.findById(id) ?: throw NotFoundException()
        if (vendor.ownerId != userId) throw ForbiddenException()
        val token = Jwt.issuer("tinto")
            .subject(vendor.id.toString())
            .claim("cafeId", vendor.id.toString())
            .claim("cafeName", vendor.name)
            .claim("jti", UUID.randomUUID().toString())
            .expiresIn(Duration.ofMinutes(10))
            .sign()
        return QrTokenResponse(token)
    }

    @POST
    @Authenticated
    @Produces(MediaType.APPLICATION_JSON)
    suspend fun createVendor(
        @Context securityContext: SecurityContext,
        body: CreateVendorRequest,
    ): Vendor {
        val ownerId = UUID.fromString(securityContext.userPrincipal.name)
        return vendorRepository.save(
            ownerId = ownerId,
            name = body.name,
            instagramUrl = body.instagramUrl,
            email = body.email,
            phoneNumber = body.phoneNumber,
            latitude = body.latitude,
            longitude = body.longitude,
            country = body.country,
            address = body.address,
        )
    }
    @PATCH
    @Authenticated
    @Path("{id}")
    @Produces(MediaType.APPLICATION_JSON)
    suspend fun updateVendor(
        @PathParam("id") id: UUID,
        @Context sc: SecurityContext,
        body: UpdateVendorRequest,
    ): Vendor {
        val userId = UUID.fromString(sc.userPrincipal.name)
        val vendor = vendorRepository.findById(id) ?: throw NotFoundException()
        if (vendor.ownerId != userId) throw ForbiddenException()
        return vendorRepository.update(
            id = id,
            name = body.name,
            instagramUrl = body.instagramUrl,
            email = body.email,
            phoneNumber = body.phoneNumber,
            latitude = body.latitude,
            longitude = body.longitude,
            country = body.country,
            address = body.address,
        ) ?: throw NotFoundException()
    }
}

data class QrTokenResponse(val token: String)

data class CreateVendorRequest(
    val name: String,
    val instagramUrl: String? = null,
    val email: String? = null,
    val phoneNumber: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val country: String? = null,
    val address: String? = null,
)

data class UpdateVendorRequest(
    val name: String,
    val instagramUrl: String? = null,
    val email: String? = null,
    val phoneNumber: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val country: String? = null,
    val address: String? = null,
)
