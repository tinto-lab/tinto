package tinto.http

import io.quarkus.logging.Log
import io.quarkus.security.Authenticated
import jakarta.inject.Inject
import jakarta.ws.rs.Consumes
import jakarta.ws.rs.POST
import jakarta.ws.rs.Path
import jakarta.ws.rs.Produces
import jakarta.ws.rs.core.Context
import jakarta.ws.rs.core.MediaType
import jakarta.ws.rs.core.SecurityContext
import java.util.UUID

@Path("/check-in")
@Authenticated
class CheckInResource {

    @Inject
    lateinit var checkInService: CheckInService

    @POST
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    suspend fun checkIn(request: CheckInRequest, @Context sc: SecurityContext): CheckInResponse {
        val userId = UUID.fromString(sc.userPrincipal.name)
        try {
            return checkInService.checkIn(userId, request)
        } catch (e: CheckInException) {
            throw e
        } catch (e: Exception) {
            Log.errorf(e, "Unexpected check-in error for user %s", userId)
            throw e
        }
    }
}
