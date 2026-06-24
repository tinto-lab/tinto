package tinto.http

import io.quarkus.security.Authenticated
import jakarta.ws.rs.BadRequestException
import jakarta.ws.rs.Consumes
import jakarta.ws.rs.DELETE
import jakarta.ws.rs.ForbiddenException
import jakarta.ws.rs.GET
import jakarta.ws.rs.NotFoundException
import jakarta.ws.rs.PATCH
import jakarta.ws.rs.POST
import jakarta.ws.rs.Path
import jakarta.ws.rs.PathParam
import jakarta.ws.rs.Produces
import jakarta.ws.rs.core.Context
import jakarta.ws.rs.core.MediaType
import jakarta.ws.rs.core.Response
import jakarta.ws.rs.core.SecurityContext
import jakarta.ws.rs.core.UriInfo
import org.jboss.resteasy.reactive.RestForm
import org.jboss.resteasy.reactive.multipart.FileUpload
import tinto.repository.VendorPhotoRepository
import tinto.repository.VendorRepository
import tinto.model.VendorPhoto
import tinto.storage.PhotoStorageService
import java.nio.file.Files
import java.util.UUID

@Path("/vendors/{vendorId}/photos")
class VendorPhotoResource(
    private val vendorRepository: VendorRepository,
    private val vendorPhotoRepository: VendorPhotoRepository,
    private val photoStorageService: PhotoStorageService
) {

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    suspend fun listPhotos(
        @PathParam("vendorId") vendorId: UUID,
        @Context uriInfo: UriInfo,
    ): List<VendorPhoto> {
        vendorRepository.findById(vendorId) ?: throw NotFoundException()
        return vendorPhotoRepository.findByVendor(vendorId).map { it.withContentUrl(uriInfo) }
    }

    @POST
    @Authenticated
    @Consumes(MediaType.MULTIPART_FORM_DATA)
    @Produces(MediaType.APPLICATION_JSON)
    suspend fun uploadPhoto(
        @PathParam("vendorId") vendorId: UUID,
        @Context sc: SecurityContext,
        @Context uriInfo: UriInfo,
        @RestForm("photo") photo: FileUpload?,
    ): Response {
        val userId = UUID.fromString(sc.userPrincipal.name)
        val vendor = vendorRepository.findById(vendorId) ?: throw NotFoundException()
        if (vendor.ownerId != userId) throw ForbiddenException()

        val file = photo ?: throw BadRequestException("photo field is required")
        val bytes = Files.readAllBytes(file.filePath())
        val contentType = file.contentType() ?: "application/octet-stream"
        val stored = photoStorageService.store(vendorId, file.fileName() ?: "photo", contentType, bytes)
        val saved = vendorPhotoRepository.save(vendorId, stored.storageKey, stored.url, contentType, bytes.size.toLong())
        return Response.status(Response.Status.CREATED).entity(saved.withContentUrl(uriInfo)).build()
    }

    @PATCH
    @Authenticated
    @Path("{photoId}")
    @Consumes(MediaType.MULTIPART_FORM_DATA)
    @Produces(MediaType.APPLICATION_JSON)
    suspend fun replacePhoto(
        @PathParam("vendorId") vendorId: UUID,
        @PathParam("photoId") photoId: UUID,
        @Context sc: SecurityContext,
        @Context uriInfo: UriInfo,
        @RestForm("photo") photo: FileUpload?,
    ): VendorPhoto {
        val userId = UUID.fromString(sc.userPrincipal.name)
        val vendor = vendorRepository.findById(vendorId) ?: throw NotFoundException()
        if (vendor.ownerId != userId) throw ForbiddenException()

        val existing = vendorPhotoRepository.findById(photoId) ?: throw NotFoundException()
        if (existing.vendorId != vendorId) throw NotFoundException()

        val file = photo ?: throw BadRequestException("photo field is required")
        val bytes = Files.readAllBytes(file.filePath())
        val contentType = file.contentType() ?: "application/octet-stream"
        val stored = photoStorageService.replace(existing.storageKey, vendorId, file.fileName() ?: "photo", contentType, bytes)
        return (vendorPhotoRepository.update(photoId, stored.storageKey, stored.url, contentType, bytes.size.toLong())
            ?: throw NotFoundException()).withContentUrl(uriInfo)
    }

    @DELETE
    @Authenticated
    @Path("{photoId}")
    suspend fun deletePhoto(
        @PathParam("vendorId") vendorId: UUID,
        @PathParam("photoId") photoId: UUID,
        @Context sc: SecurityContext,
    ): Response {
        val userId = UUID.fromString(sc.userPrincipal.name)
        val vendor = vendorRepository.findById(vendorId) ?: throw NotFoundException()
        if (vendor.ownerId != userId) throw ForbiddenException()

        val existing = vendorPhotoRepository.findById(photoId) ?: throw NotFoundException()
        if (existing.vendorId != vendorId) throw NotFoundException()

        photoStorageService.delete(existing.storageKey)
        vendorPhotoRepository.delete(photoId)
        return Response.noContent().build()
    }

    @GET
    @Path("{photoId}/content")
    suspend fun getPhotoContent(
        @PathParam("vendorId") vendorId: UUID,
        @PathParam("photoId") photoId: UUID,
    ): Response {
        val photo = vendorPhotoRepository.findById(photoId) ?: throw NotFoundException()
        if (photo.vendorId != vendorId) throw NotFoundException()
        if (photo.hiddenAt != null) throw NotFoundException()
        val bytes = photoStorageService.fetch(photo.storageKey)
        return Response.ok(bytes).type(photo.contentType).build()
    }

    private fun VendorPhoto.withContentUrl(uriInfo: UriInfo): VendorPhoto =
        copy(url = uriInfo.baseUriBuilder.path("vendors/$vendorId/photos/$id/content").build().toString())
}
