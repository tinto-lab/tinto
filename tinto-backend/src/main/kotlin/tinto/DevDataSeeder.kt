package tinto

import io.quarkus.runtime.LaunchMode
import io.quarkus.runtime.StartupEvent
import jakarta.enterprise.context.ApplicationScoped
import jakarta.enterprise.event.Observes
import kotlinx.coroutines.runBlocking
import tinto.repository.LoyaltyProgramRepository
import tinto.repository.UserRepository
import tinto.repository.VendorRepository
import tinto.repository.VendorReviewRepository
import tinto.model.Role

@ApplicationScoped
class DevDataSeeder(
    private val userRepository: UserRepository,
    private val vendorRepository: VendorRepository,
    private val loyaltyProgramRepository: LoyaltyProgramRepository,
    private val vendorReviewRepository: VendorReviewRepository
) {

    fun onStart(@Observes event: StartupEvent) {
        if (LaunchMode.current() != LaunchMode.DEVELOPMENT) return
        runBlocking { seed() }
    }

    private suspend fun seed() {
        if (vendorRepository.count() > 0) return

        // Use real account if already logged in; otherwise create a dev placeholder
        val owner = userRepository.upsert(
                provider = "GOOGLE",
                providerId = "108806361510831928447",
                email = "wang_w@gmx.de",
            ).user
        val ownerId = owner.id
        userRepository.addRole(ownerId, Role.BUSINESS)
        userRepository.updateName(ownerId, "Wei")

        val dailyGrind = vendorRepository.save(
            name = "The Daily Grind",
            instagramUrl = "https://www.instagram.com/thedailygrind",
            email = "info@thedailygrind.com",
            phoneNumber = "+1-555-123-4567",
            latitude = 34.4208,
            longitude = -119.6982,
            country = "USA",
            address = "123 Main St, Santa Barbara, CA",
        )
        vendorRepository.addOwner(dailyGrind.id, ownerId)
        loyaltyProgramRepository.create(dailyGrind.id, goalCount = 5)

        // A separate customer so at least one review is authored by someone other
        // than the owner — lets the report flow be exercised in dev without hitting
        // the "cannot report your own content" guard.
        val customer = userRepository.upsert(
            provider = "DEV",
            providerId = "dev-customer-1",
            email = "casey@example.com",
        ).user
        userRepository.updateName(customer.id, "Casey")

        vendorReviewRepository.create(dailyGrind.id, customer.id, "Casey", 5, "Best espresso in town, always a great vibe!")
        vendorReviewRepository.create(dailyGrind.id, ownerId, "Wei", 4, "Love the atmosphere. Coffee is consistently good.")
        vendorReviewRepository.create(dailyGrind.id, ownerId, "Wei", 5, "My go-to spot every morning. Staff is super friendly.")
        vendorReviewRepository.create(dailyGrind.id, ownerId, "Wei", 3, "Good coffee but can get crowded on weekends.")
        vendorReviewRepository.create(dailyGrind.id, ownerId, "Wei", 5, null)

        val cafeBlossom = vendorRepository.save(
            name = "Cafe Blossom",
            instagramUrl = "https://www.instagram.com/cafeblossom",
            email = "hello@cafeblossom.com",
            phoneNumber = "+1-555-987-6543",
            latitude = 52.0787,
            longitude = 4.2905,
            country = "Netherlands",
            address = "Anna Paulownastraat 70c, 2518BH Den Haag",
        )
        vendorRepository.addOwner(cafeBlossom.id, ownerId)
    }
}
