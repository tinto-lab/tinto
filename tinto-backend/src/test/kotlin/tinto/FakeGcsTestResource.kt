package tinto

import com.google.cloud.NoCredentials
import com.google.cloud.storage.BucketInfo
import com.google.cloud.storage.StorageOptions
import io.quarkus.test.common.QuarkusTestResourceLifecycleManager
import org.testcontainers.containers.GenericContainer
import org.testcontainers.utility.DockerImageName

class FakeGcsTestResource : QuarkusTestResourceLifecycleManager {

    companion object {
        const val BUCKET = "tinto-photos-test"

        private val container = GenericContainer(DockerImageName.parse("fsouza/fake-gcs-server:latest"))
            .apply {
                withExposedPorts(4443)
                withCommand("-scheme", "http", "-port", "4443")
            }
    }

    override fun start(): Map<String, String> {
        container.start()
        val endpoint = "http://${container.host}:${container.getMappedPort(4443)}"

        val storage = StorageOptions.newBuilder()
            .setHost(endpoint)
            .setProjectId("test-project")
            .setCredentials(NoCredentials.getInstance())
            .build().service
        storage.create(BucketInfo.of(BUCKET))

        return mapOf(
            "tinto.storage.gcs.host-override" to endpoint,
            "tinto.storage.gcs.project-id" to "test-project",
            "tinto.storage.gcs.bucket" to BUCKET,
            "tinto.storage.gcs.public-url-prefix" to "$endpoint/$BUCKET",
        )
    }

    override fun stop() {
        container.stop()
    }
}
