package tinto.http

import io.quarkus.security.Authenticated
import jakarta.inject.Inject
import jakarta.ws.rs.BadRequestException
import jakarta.ws.rs.Consumes
import jakarta.ws.rs.DELETE
import jakarta.ws.rs.ForbiddenException
import jakarta.ws.rs.NotFoundException
import jakarta.ws.rs.POST
import jakarta.ws.rs.Path
import jakarta.ws.rs.PathParam
import jakarta.ws.rs.Produces
import jakarta.ws.rs.core.Context
import jakarta.ws.rs.core.MediaType
import jakarta.ws.rs.core.SecurityContext
import tinto.db.UserRepository
import tinto.model.Role
import java.util.UUID

data class RoleRequest(val role: String)
data class UserResponse(val id: UUID, val name: String?, val email: String, val userTypes: List<String>)

@Path("/users")
@Authenticated
class UserResource {

    @Inject
    lateinit var userRepository: UserRepository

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
        userRepository.addRole(userId, role)
        val user = userRepository.findById(userId) ?: throw NotFoundException()
        return UserResponse(user.id, user.name, user.email, user.userTypes)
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
        return UserResponse(user.id, user.name, user.email, user.userTypes)
    }
}
