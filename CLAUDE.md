# Tinto — Project Guide for Claude

Tinto is a loyalty and discovery app for coffee shops. Monorepo with two sub-projects:

```
tinto/
├── tinto-backend/   # REST API (Quarkus, Kotlin, PostgreSQL)
└── tinto-ios/       # iOS client (SwiftUI, MVVM)
```

---

## tinto-backend

**Stack:** Quarkus 3.x · Kotlin · Java 25 · PostgreSQL 18 · Flyway · SmallRye JWT · Vert.x reactive SQL client · Google Cloud Storage

**Build tool:** Gradle — always use `./gradlew`, never Maven.

### Key directories

```
src/main/kotlin/tinto/
├── auth/          # AuthResource, AuthService, TokenVerifier (Google/Apple OAuth → Tinto JWT)
├── db/            # Repositories: UserRepository, VendorRepository, CheckInRepository,
│                  #               LoyaltyProgramRepository, LoyaltyCardRepository,
│                  #               VendorReviewRepository, VendorPhotoRepository
├── http/          # JAX-RS resources: AuthResource, UserResource, VendorResource,
│                  #                   CheckInResource, LoyaltyResource, VendorReviewResource,
│                  #                   VendorPhotoResource
├── model/         # Plain data classes: User, Vendor, Role (enum),
│                  #                     LoyaltyProgram, LoyaltyCard, LoyaltyCardStatus (enum),
│                  #                     ProgramStats, VendorReview, ReviewSummary, CreateReviewRequest,
│                  #                     VendorPhoto
├── storage/       # Photo storage: PhotoStorageService (interface), GcsPhotoStorageService (impl)
│                  # Dev auto-starts fsouza/fake-gcs-server via Testcontainers; prod uses GCS ADC
└── DevDataSeeder  # Dev-only startup seeder (runs only in DEVELOPMENT launch mode)

src/main/resources/
├── application.properties   # DB config, JWT config, auth provider client IDs, GCS storage config
├── privateKey.pem           # RSA private key for signing JWTs (git-ignored, must be provisioned)
├── publicKey.pem            # RSA public key for verifying JWTs (git-ignored)
└── db/migration/
    └── V1__schema.sql        # All tables (users, vendors, loyalty, reviews, photos, content_reports)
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
| PATCH | `/vendors/{id}` | Bearer (owner) | Update vendor info (name, contact, location); 403 if not owner |
| POST | `/check-in` | Bearer | Validate QR JWT and record check-in; stamps loyalty card (400 if program deactivated and customer has no existing card) |
| POST | `/loyalty/programs` | Bearer (owner) | Create a loyalty program for an owned vendor |
| GET | `/loyalty/programs/{vendorId}` | — | Get the current (newest) loyalty program for a vendor |
| GET | `/loyalty/programs/{vendorId}/all` | Bearer (owner) | List all loyalty programs for a vendor, newest first |
| PATCH | `/loyalty/programs/{programId}` | Bearer (owner) | Archive or restore a program (`{ "active": false/true }`) |
| GET | `/loyalty/programs/{programId}/stats` | Bearer (owner) | Card counts for a specific program (`activeCount`, `redeemableCount`, `redeemedCount`) |
| GET | `/loyalty/cards/mine` | Bearer | Get customer's loyalty cards (`?vendorId=` optional; `?status=active&status=redeemable` to filter — default returns all statuses including redeemed) |
| POST | `/loyalty/cards/{cardId}/redeem` | Bearer | Redeem a completed loyalty card |
| GET | `/vendors/{vendorId}/reviews` | — | List reviews for a vendor (newest first) |
| GET | `/vendors/{vendorId}/reviews/summary` | — | Average rating + total count |
| POST | `/vendors/{vendorId}/reviews` | Bearer | Submit a review (rating 1–5, optional comment) |
| GET | `/vendors/{vendorId}/photos` | — | List photos for a vendor |
| GET | `/vendors/{vendorId}/photos/{photoId}/content` | — | Fetch raw image bytes for a photo (streams from storage) |
| POST | `/vendors/{vendorId}/photos` | Bearer (owner) | Upload a photo (`multipart/form-data`, field: `photo`) |
| PATCH | `/vendors/{vendorId}/photos/{photoId}` | Bearer (owner) | Replace a photo's file |
| DELETE | `/vendors/{vendorId}/photos/{photoId}` | Bearer (owner) | Delete a photo |
| POST | `/reports` | Bearer | Report a review or photo as objectionable (`{ contentType: REVIEW\|PHOTO, contentId, reason, details? }`). A single report hides the content immediately (App Store Guideline 1.2); deduped per user; cannot report your own content. Hidden content is filtered from all read paths (review list/summary, photo list, photo content). Moderation/un-hiding is manual via DB for v1. |

### Running & testing

```bash
cd tinto-backend
./gradlew quarkusDev          # dev mode — auto-starts Postgres via Docker Dev Services
./gradlew test                # integration tests — requires Docker
./gradlew :scripts:generateQR # generate a test QR code PNG
```

Tests use real containers (Testcontainers) — Docker must be running. Each test class truncates relevant tables in `@BeforeEach`. Use `runBlocking` for `@BeforeEach` setup and `runTest` for async test bodies. Test classes: `AuthResourceTest`, `UserResourceTest`, `VendorResourceTest`, `LoyaltyResourceTest`, `CheckInResourceTest`, `VendorPhotoResourceTest`.

Photo upload tests additionally declare `@QuarkusTestResource(FakeGcsTestResource::class)` which starts a `fsouza/fake-gcs-server` container and injects the GCS endpoint config before the app starts.

### Photo storage pattern

`GcsPhotoStorageService` is the single implementation of `PhotoStorageService`. It reads injected `@ConfigProperty` fields on the Quarkus main thread (bean creation), then builds the `Storage` client lazily via Kotlin `by lazy {}` (safe to dereference on IO threads). Do NOT use a separate CDI `@Produces` method for the `Storage` bean — this causes `SRCFG00015` class-loader errors when the lazy bean is first resolved on a `Dispatchers.IO` thread.

**Always write tests for every new backend endpoint or repository method.** Add them to the relevant existing test class. Every endpoint needs at minimum: unauthenticated returns 401, happy path returns correct data, and any authorization checks (403, 404). Run `./gradlew test` after implementation to confirm all tests pass.

---

## tinto-ios

**Stack:** Swift · SwiftUI · `@Observable` (Observation framework) · Google Sign-In SDK · iOS 17+

**Project type:** `PBXFileSystemSynchronizedRootGroup` — new Swift files added to the folder are automatically included in the build without editing `project.pbxproj`.

### Key directories

```
TintoIOS/
├── Models/              # Cafe, User, Vendor, LoyaltyProgram, LoyaltyCard, ProgramStats, Review — plain Codable structs
├── ViewModels/          # AuthenticationViewModel, ExploreViewModel, ProfileViewModel,
│                        # QRCodeViewModel, LoyaltyCardViewModel, ReviewViewModel,
│                        # VendorManagementViewModel, VendorDetailViewModel,
│                        # CreateVendorViewModel
├── Views/               # AppView, ExploreView, ScanView, QRCodeView, ProfileView,
│                        # CafeDetailView, LoyaltyCardView, ConfettiView,
│                        # ReviewsView, WriteReviewView, CardView,
│                        # VendorManagementView, VendorDetailView, CreateVendorView
├── AppNavigationState   # @Observable shared navigation state: selectedTab + explorePath + vendorManagementPath
├── AuthTokenStore       # @Observable JWT store (UserDefaults-backed); injected via @Environment(AuthTokenStore.self)
├── APIClient            # Shared HTTP client — use APIClient.shared.get/post/patch; never call URLSession directly
├── CafeVMStore          # Keyed VM cache owned by ExploreView; provides stable LoyaltyCardViewModel /
│                        # ReviewViewModel instances per cafe UUID so back-navigation reuses existing VMs
├── AuthenticationService  # Google Sign-In → backend login flow
├── Color+Ghibli         # Four-color palette: ghibliInk, ghibliSubtle, ghibliSand, ghibliBackground
└── Config               # baseURL (localhost:8080 for simulator, Bonjour hostname for device)
```

### HTTP client

All network requests go through `APIClient.shared`. It automatically injects the Bearer token and throws `APIClient.APIError` on non-2xx responses (with the server's `message` field if available). Never call `URLSession` directly in a ViewModel — always use `APIClient`.

Use `JSONDecoder.api` (defined in `APIClient.swift`) for models that use snake_case keys and ISO 8601 dates (`LoyaltyCard`, `LoyaltyProgram`, `ProgramStats`, `Review`, `ReviewSummary`). Use a plain `JSONDecoder()` for models that define their own `CodingKeys` (`Cafe`, `Vendor`, `User`).

`APIClient` exposes `get`, `post`, and `patch` methods. All three inject the Bearer token automatically.

### Navigation

All navigation within the Explore tab goes through `AppNavigationState.explorePath` as `ExploreDestination` values. The five cases are:

```swift
enum ExploreDestination: Hashable {
    case cafe(Cafe)
    case cafeAfterCheckIn(Cafe)
    case reviews(Cafe)
    case loyaltyCard(Cafe)
    case writeReview(Cafe)
}
```

### Tab structure

`AppView` renders tabs conditionally by `authViewModel.activeRole`:
- **Customer**: Explore · Scan · Profile
- **Business**: Vendors · QR Code · Profile

The Vendors tab (`VendorManagementView`) replaces Explore for business users. `QRCodeView` now only displays the QR code and handles refresh — program management has moved to `VendorDetailView`.

### ViewModel ownership
**UI state ownership principle:** Keep `@State` as close to the leaf node as possible. Only lift state up when two or more sibling views genuinely need to share it. If a piece of state is only read and written by one view (or its private subviews), it belongs in that view — not in a parent, not in a ViewModel.

### Auth state in views

`AuthTokenStore` is `@Observable` and injected at the root via `.environment(AuthTokenStore.shared)`. Views that need to gate UI on auth (e.g. showing "My Loyalty Card") use `@Environment(AuthTokenStore.self) private var authTokenStore` and check `authTokenStore.token`. Do not call `AuthTokenStore.shared.token` directly inside a View body.

### Color palette

Only four colors are defined in `Color+Claude.swift`. Use only these:

| Token | Role |
|---|---|
| `claudeInk` | Primary text, interactive fills (buttons, stamps, slide thumb) |
| `claudeSubtle` | Secondary text, muted icons, star ratings, capsule borders |
| `claudeSand` | Input/search bar fill, slide-to-redeem track |
| `claudeBackground` | Page and card backgrounds |
| `claudeCrail` | Terracotta accent — highlights, badges, calls to action |

Do not introduce new color tokens. Map any new UI element to one of these four.

### View styling

Every view must apply `Color.claudeBackground.ignoresSafeArea()` as its page background and declare a navigation title. Title display mode follows screen type:

**Root tab screens** (Explore, Scan, QR Code, Profile, My Vendors) — large title, no explicit display mode needed:
```swift
.navigationTitle("Explore")
.background(Color.claudeBackground.ignoresSafeArea())
```

**Pushed detail screens** (Cafe Details, Loyalty Card, Reviews, Write a Review, Vendor Detail, New Venue) — inline title:
```swift
.navigationTitle("Cafe Details")
.navigationBarTitleDisplayMode(.inline)
.background(Color.claudeBackground.ignoresSafeArea())
```

**List-based screens** — also add `.scrollContentBackground(.hidden)` before the background to suppress the default white list fill:
```swift
.scrollContentBackground(.hidden)
.background(Color.claudeBackground.ignoresSafeArea())
```

