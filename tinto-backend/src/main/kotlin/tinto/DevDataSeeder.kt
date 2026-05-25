package tinto

import io.quarkus.runtime.LaunchMode
import io.quarkus.runtime.StartupEvent
import jakarta.enterprise.context.ApplicationScoped
import jakarta.enterprise.event.Observes
import jakarta.inject.Inject
import kotlinx.coroutines.runBlocking
import tinto.db.UserRepository
import tinto.db.VendorRepository
import tinto.model.Role

@ApplicationScoped
class DevDataSeeder {

    @Inject
    lateinit var userRepository: UserRepository

    @Inject
    lateinit var vendorRepository: VendorRepository

    fun onStart(@Observes event: StartupEvent) {
        if (LaunchMode.current() != LaunchMode.DEVELOPMENT) return
        runBlocking { seed() }
    }

    private suspend fun seed() {
        if (vendorRepository.count() > 0) return

        // Use real account if already logged in; otherwise create a dev placeholder
        val owner = userRepository.upsert(
                provider = "GOOGLE",
                providerId = "104131235133765589482",
                email = "wwang107@gmail.com",
                name = "Wei Wang",
            ).user
        val ownerId = owner.id
        userRepository.addRole(ownerId, Role.BUSINESS)

        vendorRepository.save(
            ownerId = ownerId,
            name = "The Daily Grind",
            instagramUrl = "https://www.instagram.com/thedailygrind",
            email = "info@thedailygrind.com",
            phoneNumber = "+1-555-123-4567",
            latitude = 34.4208,
            longitude = -119.6982,
            country = "USA",
            address = "123 Main St, Santa Barbara, CA",
        )

        vendorRepository.save(
            ownerId = ownerId,
            name = "Cafe Blossom",
            instagramUrl = "https://www.instagram.com/cafeblossom",
            email = "hello@cafeblossom.com",
            phoneNumber = "+1-555-987-6543",
            latitude = 52.0787,
            longitude = 4.2905,
            country = "Netherlands",
            address = "Anna Paulownastraat 70c, 2518BH Den Haag",
        )
    }
}
