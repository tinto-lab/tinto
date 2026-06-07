package tinto.storage

import com.google.cloud.NoCredentials
import com.google.cloud.storage.BlobInfo
import com.google.cloud.storage.BucketInfo
import com.google.cloud.storage.Storage
import com.google.cloud.storage.StorageOptions
import io.quarkus.runtime.LaunchMode
import jakarta.enterprise.context.ApplicationScoped
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.eclipse.microprofile.config.inject.ConfigProperty
import org.testcontainers.containers.GenericContainer
import org.testcontainers.utility.DockerImageName
import java.util.Optional
import java.util.UUID

@ApplicationScoped
class GcsPhotoStorageService : PhotoStorageService {

    // Config is injected on the Quarkus thread at bean-creation time.
    // Storage is then built lazily from these fields (no Config lookup on IO threads).

    @ConfigProperty(name = "tinto.storage.gcs.bucket", defaultValue = "tinto-photos")
    lateinit var bucket: String

    @ConfigProperty(name = "tinto.storage.gcs.public-url-prefix", defaultValue = "")
    lateinit var publicUrlPrefix: String

    // Optional — only provided in tests (by FakeGcsTestResource) and never in dev/prod
    @ConfigProperty(name = "tinto.storage.gcs.host-override")
    var hostOverride: Optional<String> = Optional.empty()

    // Optional — only required in prod; absent in dev (container) and tests (injected by resource)
    @ConfigProperty(name = "tinto.storage.gcs.project-id")
    var projectId: Optional<String> = Optional.empty()

    private val storage: Storage by lazy { buildStorage() }

    // Set in dev mode after the fake-gcs container starts; drives objectUrl() to use the download API.
    private var fakeGcsEndpoint: String = ""

    private fun buildStorage(): Storage = when {
        hostOverride.isPresent ->
            gcsAt(hostOverride.get(), projectId.orElse("test-project"))

        LaunchMode.current() == LaunchMode.DEVELOPMENT -> {
            val endpoint = DevFakeGcs.endpoint(bucket)
            fakeGcsEndpoint = endpoint
            gcsAt(endpoint, "dev-project")
        }

        else ->
            StorageOptions.newBuilder().setProjectId(projectId.orElse("")).build().service
    }

    // fake-gcs-server doesn't serve objects at /{bucket}/{object}; it requires the JSON API download path.
    private fun objectUrl(key: String): String {
        val endpoint = fakeGcsEndpoint.ifBlank { hostOverride.orElse("") }
        return if (endpoint.isNotBlank()) {
            "$endpoint/download/storage/v1/b/$bucket/o/${key.replace("/", "%2F")}?alt=media"
        } else {
            "$publicUrlPrefix/$key"
        }
    }

    private fun gcsAt(host: String, project: String): Storage =
        StorageOptions.newBuilder()
            .setHost(host)
            .setProjectId(project)
            .setCredentials(NoCredentials.getInstance())
            .build().service

    override suspend fun store(vendorId: UUID, fileName: String, contentType: String, bytes: ByteArray): StoredPhoto {
        val ext = fileName.substringAfterLast('.', "bin")
        val key = "vendors/$vendorId/${UUID.randomUUID()}.$ext"
        val blob = BlobInfo.newBuilder(bucket, key).setContentType(contentType).build()
        withContext(Dispatchers.IO) { storage.create(blob, bytes) }
        return StoredPhoto("$bucket/$key", objectUrl(key))
    }

    override suspend fun replace(
        existingKey: String,
        vendorId: UUID,
        fileName: String,
        contentType: String,
        bytes: ByteArray,
    ): StoredPhoto {
        val new = store(vendorId, fileName, contentType, bytes)
        runCatching { delete(existingKey) }
        return new
    }

    override suspend fun delete(storageKey: String) {
        val slash = storageKey.indexOf('/')
        val bkt = storageKey.substring(0, slash)
        val obj = storageKey.substring(slash + 1)
        withContext(Dispatchers.IO) { storage.delete(bkt, obj) }
    }

    override suspend fun fetch(storageKey: String): ByteArray {
        val slash = storageKey.indexOf('/')
        val bkt = storageKey.substring(0, slash)
        val obj = storageKey.substring(slash + 1)
        return withContext(Dispatchers.IO) { storage.readAllBytes(bkt, obj) }
    }
}

// JVM singleton — survives Quarkus dev-mode hot reloads
private object DevFakeGcs {
    private var _endpoint = ""

    @Synchronized
    fun endpoint(bucket: String): String {
        if (_endpoint.isNotBlank()) return _endpoint
        val c = GenericContainer(DockerImageName.parse("fsouza/fake-gcs-server:latest"))
            .apply {
                withExposedPorts(4443)
                withCommand("-scheme", "http", "-port", "4443")
            }
        c.start()
        _endpoint = "http://${c.host}:${c.getMappedPort(4443)}"
        val s = StorageOptions.newBuilder()
            .setHost(_endpoint)
            .setProjectId("dev-project")
            .setCredentials(NoCredentials.getInstance())
            .build().service
        runCatching { s.create(BucketInfo.of(bucket)) }
        return _endpoint
    }
}
