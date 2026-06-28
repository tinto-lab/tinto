package tinto.http

import io.quarkus.security.Authenticated
import io.smallrye.jwt.build.Jwt
import jakarta.ws.rs.DELETE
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
import tinto.repository.VendorRepository
import tinto.repository.VendorStaticQrRepository
import tinto.model.Vendor
import java.time.Duration
import java.util.UUID

@Path("/vendors")
class VendorResource(
    private val vendorRepository: VendorRepository,
    private val vendorStaticQrRepository: VendorStaticQrRepository,
) {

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
        if (!vendorRepository.isOwner(id, userId)) throw ForbiddenException()
        val token = Jwt.issuer("tinto")
            .subject(vendor.id.toString())
            .claim("cafeId", vendor.id.toString())
            .claim("cafeName", vendor.name)
            .claim("jti", UUID.randomUUID().toString())
            .expiresIn(Duration.ofMinutes(10))
            .sign()
        return QrTokenResponse(token)
    }

    @GET
    @Authenticated
    @Path("{id}/static-qr-token")
    @Produces(MediaType.APPLICATION_JSON)
    suspend fun getStaticQrToken(
        @PathParam("id") id: UUID,
        @Context sc: SecurityContext,
    ): QrTokenResponse {
        val userId = UUID.fromString(sc.userPrincipal.name)
        val vendor = vendorRepository.findById(id) ?: throw NotFoundException()
        if (!vendorRepository.isOwner(id, userId)) throw ForbiddenException()
        if (!vendor.staticQrEnabled) throw NotFoundException()
        val jti = vendorStaticQrRepository.findJti(id) ?: throw NotFoundException()
        val token = signStaticJwt(vendor, jti)
        return QrTokenResponse(token)
    }

    @POST
    @Authenticated
    @Path("{id}/static-qr-token")
    @Produces(MediaType.APPLICATION_JSON)
    suspend fun generateStaticQrToken(
        @PathParam("id") id: UUID,
        @Context sc: SecurityContext,
    ): QrTokenResponse {
        val userId = UUID.fromString(sc.userPrincipal.name)
        val vendor = vendorRepository.findById(id) ?: throw NotFoundException()
        if (!vendorRepository.isOwner(id, userId)) throw ForbiddenException()
        val existingJti = vendorStaticQrRepository.findJti(id)
        val jti = existingJti ?: UUID.randomUUID().toString()
        if (existingJti == null) vendorStaticQrRepository.upsert(id, jti)
        vendorRepository.setStaticQrEnabled(id, true)
        val token = signStaticJwt(vendor, jti)
        return QrTokenResponse(token)
    }

    @POST
    @Authenticated
    @Path("{id}/static-qr-token/regenerate")
    @Produces(MediaType.APPLICATION_JSON)
    suspend fun regenerateStaticQrToken(
        @PathParam("id") id: UUID,
        @Context sc: SecurityContext,
    ): QrTokenResponse {
        val userId = UUID.fromString(sc.userPrincipal.name)
        val vendor = vendorRepository.findById(id) ?: throw NotFoundException()
        if (!vendorRepository.isOwner(id, userId)) throw ForbiddenException()
        val newJti = UUID.randomUUID().toString()
        vendorStaticQrRepository.upsert(id, newJti)
        vendorRepository.setStaticQrEnabled(id, true)
        val token = signStaticJwt(vendor, newJti)
        return QrTokenResponse(token)
    }

    @DELETE
    @Authenticated
    @Path("{id}/static-qr-token")
    @Produces(MediaType.APPLICATION_JSON)
    suspend fun deleteStaticQrToken(
        @PathParam("id") id: UUID,
        @Context sc: SecurityContext,
    ): Vendor {
        val userId = UUID.fromString(sc.userPrincipal.name)
        vendorRepository.findById(id) ?: throw NotFoundException()
        if (!vendorRepository.isOwner(id, userId)) throw ForbiddenException()
        return vendorRepository.setStaticQrEnabled(id, false) ?: throw NotFoundException()
    }

    private fun signStaticJwt(vendor: Vendor, jti: String): String = Jwt.issuer("tinto")
        .claim("type", "static")
        .claim("cafeId", vendor.id.toString())
        .claim("cafeName", vendor.name)
        .claim("jti", jti)
        .sign()

    @POST
    @Authenticated
    @Produces(MediaType.APPLICATION_JSON)
    suspend fun createVendor(
        @Context securityContext: SecurityContext,
        body: CreateVendorRequest,
    ): Vendor {
        val userId = UUID.fromString(securityContext.userPrincipal.name)
        val vendor = vendorRepository.save(
            name = body.name,
            latitude = body.latitude,
            longitude = body.longitude,
            country = body.country,
            address = body.address,
            instagramUrl = body.instagramUrl,
            email = body.email,
            phoneNumber = body.phoneNumber,
        )
        vendorRepository.addOwner(vendor.id, userId)
        return vendor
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
        vendorRepository.findById(id) ?: throw NotFoundException()
        if (!vendorRepository.isOwner(id, userId)) throw ForbiddenException()
        return vendorRepository.update(
            id = id,
            name = body.name,
            latitude = body.latitude,
            longitude = body.longitude,
            country = body.country,
            address = body.address,
            instagramUrl = body.instagramUrl,
            email = body.email,
            phoneNumber = body.phoneNumber,
        ) ?: throw NotFoundException()
    }
}

data class QrTokenResponse(val token: String)

data class CreateVendorRequest(
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val country: String,
    val address: String,
    val instagramUrl: String? = null,
    val email: String? = null,
    val phoneNumber: String? = null,
)

data class UpdateVendorRequest(
    val name: String,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val country: String? = null,
    val address: String? = null,
    val instagramUrl: String? = null,
    val email: String? = null,
    val phoneNumber: String? = null,
)
