package tinto.http

import jakarta.ws.rs.core.MediaType
import jakarta.ws.rs.core.Response
import jakarta.ws.rs.ext.ExceptionMapper
import jakarta.ws.rs.ext.Provider

/**
 * Errors raised by the content-report flow. Mapped to a JSON `{ "message": ... }`
 * body so clients can surface the real reason (e.g. "You cannot report your own
 * content") instead of a generic status line.
 */
class ReportException(message: String, val status: Response.Status) : RuntimeException(message)

fun cannotReportOwnContent() = ReportException("You cannot report your own content", Response.Status.BAD_REQUEST)
fun contentNotFound()        = ReportException("The content you reported no longer exists", Response.Status.NOT_FOUND)

@Provider
class ReportExceptionMapper : ExceptionMapper<ReportException> {
    override fun toResponse(e: ReportException): Response =
        Response.status(e.status)
            .entity(mapOf("message" to e.message))
            .type(MediaType.APPLICATION_JSON)
            .build()
}
