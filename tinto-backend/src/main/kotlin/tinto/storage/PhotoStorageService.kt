package tinto.storage

import java.util.UUID

interface PhotoStorageService {
    suspend fun store(vendorId: UUID, fileName: String, contentType: String, bytes: ByteArray): StoredPhoto
    suspend fun replace(existingKey: String, vendorId: UUID, fileName: String, contentType: String, bytes: ByteArray): StoredPhoto
    suspend fun delete(storageKey: String)
    suspend fun fetch(storageKey: String): ByteArray
}

data class StoredPhoto(val storageKey: String, val url: String)
