package tinto.http

import io.quarkus.security.Authenticated
import jakarta.ws.rs.BadRequestException
import jakarta.ws.rs.Consumes
import jakarta.ws.rs.DELETE
import jakarta.ws.rs.GET
import jakarta.ws.rs.ForbiddenException
import jakarta.ws.rs.NotFoundException
import jakarta.ws.rs.PATCH
import jakarta.ws.rs.POST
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

data class RoleRequest(val role: String)
data class UpdateNameRequest(val name: String)
data class UserResponse(val id: UUID, val email: String, val name: String?, val userTypes: List<String>)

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
        return UserResponse(user.id, user.email, user.name, user.userTypes)
    }

    @POST
    @Path("/{userId}/roles")
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    suspend fun addRole(
        @PathParam("userId") userId: UUID,
        request: RoleRequest,
        @Context sc: SecurityContext,
    ): UserResponse {
        if (UUID.fromString(sc.userPrincipal.name) != userId) throw ForbiddenException()
        val role = runCatching { Role.valueOf(request.role.uppercase()) }.getOrElse { throw BadRequestException("Unknown role: ${request.role}") }
        if (role == Role.BUSINESS) throw ForbiddenException("Business role requires approval")
        userRepository.addRole(userId, role)
        val user = userRepository.findById(userId) ?: throw NotFoundException()
        return UserResponse(user.id, user.email, user.name, user.userTypes)
    }

    @DELETE
    @Path("/{userId}/roles/{role}")
    @Produces(MediaType.APPLICATION_JSON)
    suspend fun removeRole(
        @PathParam("userId") userId: UUID,
        @PathParam("role") role: String,
        @Context sc: SecurityContext,
    ): UserResponse {
        if (UUID.fromString(sc.userPrincipal.name) != userId) throw ForbiddenException()
        val parsedRole = runCatching { Role.valueOf(role.uppercase()) }.getOrElse { throw BadRequestException("Unknown role: $role") }
        val removed = userRepository.removeRole(userId, parsedRole)
        if (!removed) throw BadRequestException("Cannot remove the only role")
        val user = userRepository.findById(userId) ?: throw NotFoundException()
        return UserResponse(user.id, user.email, user.name, user.userTypes)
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
        return UserResponse(user.id, user.email, user.name, user.userTypes)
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
