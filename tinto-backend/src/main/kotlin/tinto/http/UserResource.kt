package tinto.http

import io.quarkus.security.Authenticated
import jakarta.ws.rs.BadRequestException
import jakarta.ws.rs.Consumes
import jakarta.ws.rs.DELETE
import jakarta.ws.rs.GET
import jakarta.ws.rs.ForbiddenException
import jakarta.ws.rs.NotFoundException
import jakarta.ws.rs.PATCH
import jakarta.ws.rs.Path
import jakarta.ws.rs.PathParam
import jakarta.ws.rs.Produces
import jakarta.ws.rs.QueryParam
import jakarta.ws.rs.core.Context
import jakarta.ws.rs.core.MediaType
import jakarta.ws.rs.core.Response
import jakarta.ws.rs.core.SecurityContext
import tinto.repository.UserRepository
import tinto.repository.VendorRepository
import tinto.repository.VendorPhotoRepository
import tinto.storage.PhotoStorageService
import tinto.auth.AppleRevocationService
import tinto.model.Role
import java.util.UUID

data class UpdateNameRequest(val name: String)
data class UserResponse(val id: UUID, val email: String, val name: String?, val roles: List<Role>)

@Path("/users")
@Authenticated
class UserResource(
    private val userRepository: UserRepository,
    private val vendorRepository: VendorRepository,
    private val vendorPhotoRepository: VendorPhotoRepository,
    private val photoStorageService: PhotoStorageService,
    private val appleRevocationService: AppleRevocationService,
) {

    @GET
    @Path("/{userId}")
    @Produces(MediaType.APPLICATION_JSON)
    suspend fun getUser(
        @PathParam("userId") userId: UUID,
        @Context sc: SecurityContext,
    ): UserResponse {
        if (UUID.fromString(sc.userPrincipal.name) != userId) throw ForbiddenException()
        val user = userRepository.findById(userId) ?: throw NotFoundException()
        return UserResponse(user.id, user.email, user.name, user.roles)
    }

    @PATCH
    @Path("/{userId}")
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    suspend fun updateName(
        @PathParam("userId") userId: UUID,
        request: UpdateNameRequest,
        @Context sc: SecurityContext,
    ): UserResponse {
        if (UUID.fromString(sc.userPrincipal.name) != userId) throw ForbiddenException()
        val trimmed = request.name.trim()
        if (trimmed.isBlank()) throw BadRequestException("Name cannot be blank")
        if (trimmed.length > 100) throw BadRequestException("Name cannot exceed 100 characters")
        userRepository.updateName(userId, trimmed)
        val user = userRepository.findById(userId) ?: throw NotFoundException()
        return UserResponse(user.id, user.email, user.name, user.roles)
    }

    @DELETE
    @Path("/{userId}")
    suspend fun deleteUser(
        @PathParam("userId") userId: UUID,
        @QueryParam("appleCode") appleCode: String?,
        @Context sc: SecurityContext,
    ): Response {
        if (UUID.fromString(sc.userPrincipal.name) != userId) throw ForbiddenException()

        // 1. Revoke Apple token if provided
        if (!appleCode.isNullOrBlank()) {
            appleRevocationService.revokeToken(appleCode)
        }

        // 2. Clean up GCS files of any vendors owned by the user
        val vendors = vendorRepository.findByOwner(userId)
        for (vendor in vendors) {
            val photos = vendorPhotoRepository.findByVendor(vendor.id)
            for (photo in photos) {
                runCatching {
                    photoStorageService.delete(photo.storageKey)
                }
            }
        }

        // 3. Delete user from database (cascades will delete user_roles, vendors, check_ins, etc.)
        userRepository.delete(userId)

        return Response.noContent().build()
    }
}
