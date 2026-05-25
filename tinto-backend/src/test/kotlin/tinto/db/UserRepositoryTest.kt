package tinto.db

import io.quarkus.test.common.QuarkusTestResource
import io.quarkus.test.junit.QuarkusTest
import io.smallrye.mutiny.coroutines.awaitSuspending
import io.vertx.mutiny.sqlclient.Pool
import jakarta.inject.Inject
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import tinto.PostgresTestResource

@QuarkusTest
@QuarkusTestResource(PostgresTestResource::class)
class UserRepositoryTest {

    @Inject
    lateinit var repository: UserRepository

    @Inject
    lateinit var client: Pool

    // JUnit 5 lifecycle methods cannot be suspend
    @BeforeEach
    fun cleanUp() {
        runBlocking {
            client.query("TRUNCATE TABLE users").execute().awaitSuspending()
        }
    }

    // --- findByProviderId ---

    @Test
    fun `findByProviderId returns null when user does not exist`() = runTest {
        val result = repository.findByProviderId("GOOGLE", "nonexistent-sub")
        assertNull(result)
    }

    @Test
    fun `findByProviderId returns user when found`() = runTest {
        val created = repository.upsert("GOOGLE", "google-sub-123", "user@example.com", "Alice", "CUSTOMER").user

        val found = repository.findByProviderId("GOOGLE", "google-sub-123")

        assertNotNull(found)
        assertEquals(created.id, found!!.id)
        assertEquals("user@example.com", found.email)
        assertEquals("Alice", found.name)
        assertEquals("GOOGLE", found.provider)
        assertEquals("google-sub-123", found.providerId)
        assertEquals("CUSTOMER", found.userType)
    }

    @Test
    fun `findByProviderId returns null when provider does not match`() = runTest {
        repository.upsert("GOOGLE", "sub-123", "user@example.com", "Alice", "CUSTOMER")

        val result = repository.findByProviderId("APPLE", "sub-123")

        assertNull(result)
    }

    // --- upsert ---

    @Test
    fun `upsert creates a new user and returns all fields`() = runTest {
        val result = repository.upsert("GOOGLE", "sub-abc", "new@example.com", "Bob", "CUSTOMER")

        assertNotNull(result.user.id)
        assertEquals("new@example.com", result.user.email)
        assertEquals("Bob", result.user.name)
        assertEquals("GOOGLE", result.user.provider)
        assertEquals("sub-abc", result.user.providerId)
        assertEquals("CUSTOMER", result.user.userType)
        assertNotNull(result.user.createdAt)
        assertEquals(true, result.isNewUser)
    }

    @Test
    fun `upsert stores and returns BUSINESS user type`() = runTest {
        val result = repository.upsert("GOOGLE", "sub-biz", "biz@example.com", "Biz Owner", "BUSINESS")

        assertEquals("BUSINESS", result.user.userType)
        assertEquals(true, result.isNewUser)
    }

    @Test
    fun `upsert updates user type on conflict`() = runTest {
        repository.upsert("GOOGLE", "sub-switch", "user@example.com", "Eve", "CUSTOMER")
        val updated = repository.upsert("GOOGLE", "sub-switch", "user@example.com", "Eve", "BUSINESS")

        assertEquals("BUSINESS", updated.user.userType)
        assertEquals(false, updated.isNewUser)
    }

    @Test
    fun `upsert returns same id on subsequent call with same provider and providerId`() = runTest {
        val first = repository.upsert("APPLE", "apple-sub-999", "a@example.com", "Carol", "CUSTOMER")
        val second = repository.upsert("APPLE", "apple-sub-999", "a@example.com", "Carol", "CUSTOMER")

        assertEquals(first.user.id, second.user.id)
        assertEquals(false, second.isNewUser)
    }

    @Test
    fun `upsert updates email on conflict`() = runTest {
        repository.upsert("GOOGLE", "sub-xyz", "old@example.com", "Dave", "CUSTOMER")
        val updated = repository.upsert("GOOGLE", "sub-xyz", "new@example.com", "Dave", "CUSTOMER")

        assertEquals("new@example.com", updated.user.email)
    }

    @Test
    fun `upsert handles null name`() = runTest {
        val result = repository.upsert("APPLE", "apple-sub-null", "anon@example.com", null, "CUSTOMER")

        assertNull(result.user.name)
        assertEquals("anon@example.com", result.user.email)
    }
}
