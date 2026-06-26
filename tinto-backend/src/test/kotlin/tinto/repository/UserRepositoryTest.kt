package tinto.repository

import io.quarkus.test.common.QuarkusTestResource
import io.quarkus.test.junit.QuarkusTest
import io.smallrye.mutiny.coroutines.awaitSuspending
import io.vertx.mutiny.sqlclient.Pool
import jakarta.inject.Inject
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import tinto.model.Role
import org.junit.jupiter.api.Test
import tinto.PostgresTestResource

@QuarkusTest
@QuarkusTestResource(PostgresTestResource::class)
class UserRepositoryTest {

    @Inject
    lateinit var repository: UserRepository

    @Inject
    lateinit var client: Pool

    @BeforeEach
    fun cleanUp() {
        runBlocking {
            client.query("TRUNCATE TABLE users CASCADE").execute().awaitSuspending()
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
        val created = repository.upsert("GOOGLE", "google-sub-123", "user@example.com").user

        val found = repository.findByProviderId("GOOGLE", "google-sub-123")

        assertNotNull(found)
        assertEquals(created.id, found!!.id)
        assertEquals("user@example.com", found.email)
        assertEquals("GOOGLE", found.provider)
        assertEquals("google-sub-123", found.providerId)
        assertEquals(emptyList<Role>(), found.roles)
    }

    @Test
    fun `findByProviderId returns null when provider does not match`() = runTest {
        repository.upsert("GOOGLE", "sub-123", "user@example.com")

        val result = repository.findByProviderId("APPLE", "sub-123")

        assertNull(result)
    }

    // --- upsert ---

    @Test
    fun `upsert creates a new user with no roles and returns all fields`() = runTest {
        val result = repository.upsert("GOOGLE", "sub-abc", "new@example.com")

        assertNotNull(result.user.id)
        assertEquals("new@example.com", result.user.email)
        assertEquals("GOOGLE", result.user.provider)
        assertEquals("sub-abc", result.user.providerId)
        assertEquals(emptyList<Role>(), result.user.roles)
        assertNotNull(result.user.createdAt)
        assertTrue(result.isNewUser)
    }

    @Test
    fun `upsert returns same id on subsequent call with same provider and providerId`() = runTest {
        val first = repository.upsert("APPLE", "apple-sub-999", "a@example.com")
        val second = repository.upsert("APPLE", "apple-sub-999", "a@example.com")

        assertEquals(first.user.id, second.user.id)
        assertFalse(second.isNewUser)
    }

    @Test
    fun `upsert updates email on conflict`() = runTest {
        repository.upsert("GOOGLE", "sub-xyz", "old@example.com")
        val updated = repository.upsert("GOOGLE", "sub-xyz", "new@example.com")

        assertEquals("new@example.com", updated.user.email)
    }

    // --- addRole / removeRole / getRoles ---

    @Test
    fun `addRole grants a role to the user`() = runTest {
        val user = repository.upsert("GOOGLE", "sub-cap", "r@example.com").user

        repository.addRole(user.id, Role.BUSINESS)
        val roles = repository.getRoles(user.id)

        assertEquals(listOf(Role.BUSINESS), roles)
    }

    @Test
    fun `addRole is idempotent when role already exists`() = runTest {
        val user = repository.upsert("GOOGLE", "sub-idem", "i@example.com").user

        repository.addRole(user.id, Role.BUSINESS)
        repository.addRole(user.id, Role.BUSINESS)
        val roles = repository.getRoles(user.id)

        assertEquals(1, roles.size)
    }

    @Test
    fun `removeRole removes an existing role`() = runTest {
        val user = repository.upsert("GOOGLE", "sub-rem", "rem@example.com").user
        repository.addRole(user.id, Role.BUSINESS)

        val removed = repository.removeRole(user.id, Role.BUSINESS)

        assertTrue(removed)
        assertEquals(emptyList<Role>(), repository.getRoles(user.id))
    }

    @Test
    fun `removeRole returns false when the user does not have it`() = runTest {
        val user = repository.upsert("GOOGLE", "sub-none", "none@example.com").user

        val removed = repository.removeRole(user.id, Role.BUSINESS)

        assertFalse(removed)
        assertEquals(emptyList<Role>(), repository.getRoles(user.id))
    }
}
