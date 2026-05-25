package tinto.http

import jakarta.ws.rs.core.MediaType
import jakarta.ws.rs.core.Response
import jakarta.ws.rs.ext.ExceptionMapper
import jakarta.ws.rs.ext.Provider

@Provider
class CheckInExceptionMapper : ExceptionMapper<CheckInException> {
    override fun toResponse(e: CheckInException): Response =
        Response.status(e.status)
            .entity(mapOf("message" to e.message))
            .type(MediaType.APPLICATION_JSON)
            .build()
}
