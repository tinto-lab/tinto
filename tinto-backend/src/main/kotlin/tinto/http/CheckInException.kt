package tinto.http

import jakarta.ws.rs.core.Response

class CheckInException(message: String, val status: Response.Status) : RuntimeException(message)

fun invalidToken()     = CheckInException("QR code is not valid",                Response.Status.BAD_REQUEST)
fun invalidSignature() = CheckInException("QR code signature is invalid",         Response.Status.BAD_REQUEST)
fun invalidIssuer()    = CheckInException("QR code was not issued by Tinto",      Response.Status.BAD_REQUEST)
fun expiredToken()     = CheckInException("QR code has expired",                  Response.Status.BAD_REQUEST)
fun missingClaims()    = CheckInException("QR code is missing required fields",   Response.Status.BAD_REQUEST)
fun alreadyUsed()      = CheckInException("QR code has already been used",        Response.Status.CONFLICT)
fun staleStaticToken() = CheckInException("This QR code is no longer valid. Please ask the barista for the current code.", Response.Status.GONE)
fun checkInCooldown()  = CheckInException("You've already checked in recently. Please wait before trying again.",          Response.Status.TOO_MANY_REQUESTS)
