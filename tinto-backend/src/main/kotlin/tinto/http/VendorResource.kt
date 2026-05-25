package tinto.http

import io.quarkus.security.Authenticated
import io.smallrye.jwt.build.Jwt
import jakarta.annotation.PostConstruct
import jakarta.inject.Inject
import jakarta.ws.rs.ForbiddenException
import jakarta.ws.rs.GET
import jakarta.ws.rs.NotFoundException
import jakarta.ws.rs.POST
import jakarta.ws.rs.Path
import jakarta.ws.rs.PathParam
import jakarta.ws.rs.Produces
import jakarta.ws.rs.QueryParam
import jakarta.ws.rs.core.Context
import jakarta.ws.rs.core.MediaType
import jakarta.ws.rs.core.SecurityContext
import kotlinx.coroutines.runBlocking
import tinto.db.VendorRepository
import tinto.model.Vendor
import java.security.KeyFactory
import java.security.PrivateKey
import java.security.spec.PKCS8EncodedKeySpec
import java.time.Duration
import java.util.Base64
import java.util.UUID

@Path("/vendors")
class VendorResource {

    @Inject
    lateinit var vendorRepository: VendorRepository

    private lateinit var privateKey: PrivateKey

    @PostConstruct
    fun init() {
        val pem = VendorResource::class.java.getResourceAsStream("/privateKey.pem")!!
            .reader().readText()
            .replace("-----BEGIN PRIVATE KEY-----", "")
            .replace("-----END PRIVATE KEY-----", "")
            .replace(Regex("\\s"), "")
        privateKey = KeyFactory.getInstance("RSA")
            .generatePrivate(PKCS8EncodedKeySpec(Base64.getDecoder().decode(pem)))
    }

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    fun searchVendors(
        @QueryParam("name") name: String?
    ): List<Vendor> = runBlocking {
        if (name.isNullOrBlank()) vendorRepository.findAll()
        else vendorRepository.findByNameContaining(name)
    }

    @GET
    @Path("cafes")
    @Produces(MediaType.APPLICATION_JSON)
    fun getCafes(): List<Vendor> = runBlocking {
        vendorRepository.findAll()
    }

    @GET
    @Authenticated
    @Path("mine")
    @Produces(MediaType.APPLICATION_JSON)
    fun getMyVendors(@Context sc: SecurityContext): List<Vendor> = runBlocking {
        val userId = UUID.fromString(sc.userPrincipal.name)
        vendorRepository.findByOwner(userId)
    }

    @GET
    @Authenticated
    @Path("{id}/qr-token")
    @Produces(MediaType.APPLICATION_JSON)
    fun getQrToken(
        @PathParam("id") id: UUID,
        @Context sc: SecurityContext,
    ): QrTokenResponse = runBlocking {
        val userId = UUID.fromString(sc.userPrincipal.name)
        val vendor = vendorRepository.findById(id) ?: throw NotFoundException()
        if (vendor.ownerId != userId) throw ForbiddenException()
        val token = Jwt.issuer("tinto")
            .subject(vendor.id.toString())
            .claim("cafeId", vendor.id.toString())
            .claim("cafeName", vendor.name)
            .claim("jti", UUID.randomUUID().toString())
            .expiresIn(Duration.ofMinutes(10))
            .sign(privateKey)
        QrTokenResponse(token)
    }

    @POST
    @Authenticated
    @Path("cafes")
    @Produces(MediaType.APPLICATION_JSON)
    fun createCafe(
        @Context securityContext: SecurityContext,
        body: CreateVendorRequest,
    ): Vendor = runBlocking {
        val ownerId = UUID.fromString(securityContext.userPrincipal.name)
        vendorRepository.save(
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
