# Tinto — Project Guide for Claude

Tinto is a loyalty and discovery app for coffee shops. Monorepo with two sub-projects:

```
tinto/
├── tinto-backend/   # REST API (Quarkus, Kotlin, PostgreSQL)
└── tinto-ios/       # iOS client (SwiftUI, MVVM)
```

---

## tinto-backend

**Stack:** Quarkus 3.x · Kotlin · Java 25 · PostgreSQL 18 · Flyway · SmallRye JWT · Vert.x reactive SQL client

**Build tool:** Gradle — always use `./gradlew`, never Maven.

### Key directories

```
src/main/kotlin/tinto/
├── auth/          # AuthResource, AuthService, TokenVerifier (Google/Apple OAuth → Tinto JWT)
├── db/            # Repositories: UserRepository, VendorRepository, CheckInRepository,
│                  #               LoyaltyProgramRepository, LoyaltyCardRepository,
│                  #               VendorReviewRepository
├── http/          # JAX-RS resources: AuthResource, UserResource, VendorResource,
│                  #                   CheckInResource, LoyaltyResource, VendorReviewResource
├── model/         # Plain data classes: User, Vendor, Role (enum),
│                  #                     LoyaltyProgram, LoyaltyCard, LoyaltyCardStatus (enum),
│                  #                     VendorReview, ReviewSummary, CreateReviewRequest
└── DevDataSeeder  # Dev-only startup seeder (runs only in DEVELOPMENT launch mode)

src/main/resources/
├── application.properties   # DB config, JWT config, auth provider client IDs
├── privateKey.pem           # RSA private key for signing JWTs (git-ignored, must be provisioned)
├── publicKey.pem            # RSA public key for verifying JWTs (git-ignored)
└── db/migration/            # Flyway SQL migrations (V1–V8; no migration needed for programStartedAt — joined at query time)
```

### Repository pattern

All repos are `@ApplicationScoped`, inject `io.vertx.mutiny.sqlclient.Pool`, use `awaitSuspending()` for async, and map rows manually (no ORM). Follow `UserRepository` as the canonical example.

### Roles

Roles are defined in `tinto.model.Role` enum: `CUSTOMER`, `BUSINESS`. Always use `Role.CUSTOMER` / `Role.BUSINESS` — never raw strings. The iOS frontend maps these to `UserType.customer` / `UserType.business`.

### JWT signing

QR code JWTs are signed with the RSA private key loaded from `/privateKey.pem` (classpath). See `VendorResource.getQrToken()` and `scripts/src/main/kotlin/tinto/dev/GenerateQR.kt` for the signing pattern. Tokens carry `cafeId`, `cafeName`, `jti`, `iss=tinto`, and expire in 10 minutes.

### Dev seeding

`DevDataSeeder` runs on startup in dev mode only. It upserts a `BUSINESS` user, seeds 2 vendors owned by them, creates a loyalty program (goal: 5 check-ins) for "The Daily Grind", and seeds 5 sample reviews for that vendor. Skips if vendors table already has rows.

### API surface

| Method | Path | Auth | Description |
|--------|------|------|-------------|
| POST | `/auth/login` | — | Exchange Google/Apple token for Tinto JWT |
| POST | `/users/{id}/roles` | Bearer | Add role to own account |
| DELETE | `/users/{id}/roles/{role}` | Bearer | Remove role from own account |
| GET | `/vendors` | — | List/search all vendors (`?name=`) |
| GET | `/vendors/{id}` | — | Get a single vendor by ID |
| GET | `/vendors/mine` | Bearer | List vendors owned by the authenticated user |
| GET | `/vendors/{id}/qr-token` | Bearer | Generate signed QR JWT for owned vendor |
| POST | `/vendors` | Bearer | Create a vendor |
| POST | `/check-in` | Bearer | Validate QR JWT and record check-in (also stamps loyalty card) |
| POST | `/loyalty/programs` | Bearer (owner) | Create a loyalty program for an owned vendor |
| GET | `/loyalty/programs/{vendorId}` | — | Get the current (newest) loyalty program for a vendor |
| GET | `/loyalty/cards/mine` | Bearer | Get customer's loyalty cards (`?vendorId=` optional; `?status=active&status=redeemable` to filter — default returns all statuses including redeemed) |
| POST | `/loyalty/cards/{cardId}/redeem` | Bearer | Redeem a completed loyalty card |
| GET | `/vendors/{vendorId}/reviews` | — | List reviews for a vendor (newest first) |
| GET | `/vendors/{vendorId}/reviews/summary` | — | Average rating + total count |
| POST | `/vendors/{vendorId}/reviews` | Bearer | Submit a review (rating 1–5, optional comment) |

### Running & testing

```bash
cd tinto-backend
./gradlew quarkusDev          # dev mode — auto-starts Postgres via Docker Dev Services
./gradlew test                # integration tests — requires Docker
./gradlew :scripts:generateQR # generate a test QR code PNG
```

Tests use a real PostgreSQL container (Testcontainers). Each test class truncates relevant tables in `@BeforeEach`. Use `runTest` (not `runBlocking`) for coroutine setup in test classes.

---

## tinto-ios

**Stack:** Swift · SwiftUI · `@Observable` (Observation framework) · Google Sign-In SDK · iOS 17+

**Project type:** `PBXFileSystemSynchronizedRootGroup` — new Swift files added to the folder are automatically included in the build without editing `project.pbxproj`.

### Key directories

```
TintoIOS/
├── Models/              # Cafe, User, Vendor, LoyaltyProgram, LoyaltyCard, Review — plain Codable structs
├── ViewModels/          # AuthenticationViewModel, ExploreViewModel, ProfileViewModel,
│                        # QRCodeViewModel, LoyaltyCardViewModel, ReviewViewModel
├── Views/               # AppView, ExploreView, ScanView, QRCodeView, ProfileView,
│                        # CafeDetailView, LoyaltyCardView, ConfettiView,
│                        # ReviewsView, WriteReviewView
├── AppNavigationState   # @Observable shared navigation state: selectedTab + explorePath
├── AuthTokenStore       # Stores/retrieves the Tinto JWT from UserDefaults
├── AuthenticationService  # Google Sign-In → backend login flow
└── Config               # baseURL (localhost:8080 for simulator, Bonjour hostname for device)
```

