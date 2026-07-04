# Tinto — Project Guide for Claude

Tinto is a loyalty and discovery app for coffee shops. Monorepo with two sub-projects:

```
tinto/
├── tinto-backend/   # REST API (Quarkus, Kotlin, PostgreSQL)
├── tinto-ios/       # iOS client (SwiftUI, MVVM)
└── tinto-android/   # Android client (Kotlin, Jetpack Compose, MVVM)
```

---

## tinto-backend

**Stack:** Quarkus 3.x · Kotlin · Java 25 · PostgreSQL 18 · Flyway · SmallRye JWT · Vert.x reactive SQL client · Google Cloud Storage

**Build tool:** Gradle — always use `./gradlew`, never Maven.

### Key directories

```
src/main/kotlin/tinto/
├── auth/          # AuthResource, AuthService, TokenVerifier, AppleRevocationService
│                  #   (OAuth + email/password → Tinto JWT; BCrypt via quarkus-elytron-security-common)
├── repository/    # UserRepository, VendorRepository, VendorStaticQrRepository, CheckInRepository,
│                  #   LoyaltyProgramRepository, LoyaltyCardRepository, VendorReviewRepository,
│                  #   VendorPhotoRepository, ContentReportRepository
├── http/          # JAX-RS resources + services: UserResource, VendorResource, VendorPhotoResource,
│                  #   CheckInResource/CheckInService, LoyaltyResource, VendorReviewResource,
│                  #   ReportResource, plus CheckIn/Report exceptions + mappers
├── model/         # Plain data classes: User, Role (enum), Vendor, LoyaltyProgram, LoyaltyCard,
│                  #   LoyaltyCardStatus (enum), ProgramStats, VendorReview, ReviewSummary,
│                  #   CreateReviewRequest, VendorPhoto, ContentReport (+ ReportableType/ReportReason)
├── storage/       # Photo storage: PhotoStorageService (interface), GcsPhotoStorageService (impl)
│                  # Dev auto-starts fsouza/fake-gcs-server via Testcontainers; prod uses GCS ADC
└── DevDataSeeder  # Dev-only startup seeder (runs only in DEVELOPMENT launch mode)

src/main/resources/
├── application.properties   # DB config, JWT config, auth provider client IDs, GCS storage config
├── privateKey.pem           # RSA private key for signing JWTs (git-ignored, must be provisioned)
├── publicKey.pem            # RSA public key for verifying JWTs (git-ignored)
└── db/migration/            # V1 core schema · V2 user name + review snapshot
    └── ...                  #   V3 static QR (vendor_static_qr, cooldown) · V4 vendor_owners join table
    └── ...                  #   V5 users.password_hash (email/password auth)
```

### Repository pattern

All repos are `@ApplicationScoped`, inject `io.vertx.mutiny.sqlclient.Pool`, use `awaitSuspending()` for async, and map rows manually (no ORM). Follow `UserRepository` as the canonical example.

### Roles

Every account is implicitly a customer. The only stored/elevated role is `tinto.model.Role.BUSINESS`, granted out of band (no API adds it). `user_roles` only persists `BUSINESS`, and a plain customer's `roles` list is empty. The iOS frontend mirrors this with `User.Role.business` plus a separate `UserMode` (customer/business) for the active mode.

### Identity & providers

Identity is **provider-siloed** via the `users (provider, provider_id)` `UNIQUE`
constraint. OAuth accounts use `provider` = `GOOGLE`/`APPLE`. Email/password
accounts use `provider = 'EMAIL'`, `provider_id = <lowercased email>`, so email
uniqueness for EMAIL accounts is enforced by that same index — there is **no
global `email` unique constraint** (the same address can exist under different
providers, and an EMAIL account is separate from a same-address Google/Apple
one; v1 does not link them). `users.password_hash` (V5, BCrypt) is set only for
EMAIL accounts and is **never** placed on the `User` model — it's read only via
`UserRepository.findPasswordLoginByEmail`. Registration/login live in
`AuthService.register` / `loginWithPassword`; the OAuth path stays in `login`.

### Vendor ownership

Ownership lives in the `vendor_owners` join table (a vendor may have multiple owners). Use `VendorRepository.isOwner()` / `addOwner()` / `findByOwner()` — there is no `owner_id` column.

### JWT signing

QR JWTs are signed with the RSA private key from `/privateKey.pem` (classpath) and verified against `publicKey.pem`. Two kinds, both carrying `cafeId`, `cafeName`, `jti`, `iss=tinto`:
- **Dynamic** — `VendorResource.getQrToken()`, 10-minute `exp`, single-use (unique `qr_jti`).
- **Static** — `VendorResource.signStaticJwt()`, `type=static`, no expiry; `jti` stored in `vendor_static_qr` and checked on check-in. Regenerating rotates the `jti` and invalidates printed codes; an optional per-program cooldown limits repeat scans.

See `scripts/src/main/kotlin/tinto/dev/GenerateQR.kt` for the signing pattern.

### Dev seeding

`DevDataSeeder` runs on startup in dev mode only. It upserts a `BUSINESS` user, seeds 2 vendors owned by them (via `vendor_owners`), creates a loyalty program (goal: 5 check-ins) for "The Daily Grind", and seeds sample reviews for that vendor. Skips if the vendors table already has rows.

### API surface

| Method | Path | Auth | Description |
|--------|------|------|-------------|
| POST | `/auth/login` | — | Exchange Google/Apple token for Tinto JWT |
| POST | `/auth/register` | — | Create an email/password account (`{ email, password, name? }`); returns Tinto JWT. 400 invalid email / password < 8 chars; 409 email already registered |
| POST | `/auth/login/email` | — | Email/password login (`{ email, password }`); returns Tinto JWT. 401 with a generic message for both wrong password and unknown email |
| GET | `/users/{id}` | Bearer (self) | Get own profile (id, email, name, roles) |
| PATCH | `/users/{id}` | Bearer (self) | Update display name (trimmed, non-blank, ≤100 chars) |
| DELETE | `/users/{id}` | Bearer (self) | Delete account (`?appleCode=` revokes Apple token); removes owned photos + cascades |
| GET | `/vendors` | — | List/search all vendors (`?name=`) |
| GET | `/vendors/{id}` | — | Get a single vendor by ID |
| GET | `/vendors/mine` | Bearer | List vendors owned by the authenticated user |
| GET | `/vendors/{id}/qr-token` | Bearer (owner) | Generate dynamic QR JWT (10-min expiry) for owned vendor |
| GET | `/vendors/{id}/static-qr-token` | Bearer (owner) | Get current static QR token (404 if not enabled) |
| POST | `/vendors/{id}/static-qr-token` | Bearer (owner) | Enable static QR + return token |
| POST | `/vendors/{id}/static-qr-token/regenerate` | Bearer (owner) | Rotate static `jti` (invalidates printed codes) + return token |
| DELETE | `/vendors/{id}/static-qr-token` | Bearer (owner) | Disable static QR; returns updated vendor |
| POST | `/vendors` | Bearer | Create a vendor (caller becomes owner) |
| PATCH | `/vendors/{id}` | Bearer (owner) | Update vendor info (name, contact, location); 403 if not owner |
| POST | `/check-in` | Bearer | Validate dynamic/static QR JWT and record check-in; stamps loyalty card (400 if program deactivated and customer has no existing card; 410 stale static token; 429 static cooldown) |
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

Tests use real containers (Testcontainers) — Docker must be running. Each test class truncates relevant tables in `@BeforeEach`. Use `runBlocking` for `@BeforeEach` setup and `runTest` for async test bodies. Test classes: `AuthResourceTest`, `AppleTokenVerifierTest`, `UserResourceTest`, `UserRepositoryTest`, `VendorResourceTest`, `VendorReviewResourceTest`, `LoyaltyResourceTest`, `CheckInResourceTest`, `VendorPhotoResourceTest`, `ReportResourceTest`.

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
├── Models/              # User (+ Role/UserMode), Cafe, LoyaltyProgram, LoyaltyCard,
│                        #   ProgramStats, Review, CafePhoto, ContentReport — plain Codable structs
├── ViewModels/          # AuthenticationViewModel, ExploreViewModel, ProfileViewModel,
│                        #   QRCodeViewModel, LoyaltyCardViewModel, ReviewViewModel, ReportViewModel,
│                        #   CafeManagementViewModel, CafeOwnerViewModel, CafePhotoViewModel,
│                        #   CreateCafeViewModel
├── Views/               # AppView, ExploreView, ScanView, QRCodeView, ProfileView, MoreView,
│                        #   SettingsView, AboutView, NameSetupView, BusinessSignupView,
│                        #   CafeDetailView, PhotoCarouselView, LoyaltyCardView, ConfettiView,
│                        #   ReviewsView, WriteReviewView, ReportContentView, CardView,
│                        #   CafeManagementView, CafeOwnerDetailView, CreateCafeView,
│                        #   PhotoEditSlotsView, MailComposeView, SafariView
├── AppNavigationState   # @Observable shared navigation state: selectedTab + explorePath + cafeManagementPath
├── AuthTokenStore       # @Observable JWT store (UserDefaults-backed); injected via @Environment(AuthTokenStore.self)
├── APIClient            # Shared HTTP client — use APIClient.shared.get/post/patch/delete; never call URLSession directly
├── CafeVMStore          # Keyed VM cache owned by ExploreView; provides stable LoyaltyCardViewModel /
│                        #   ReviewViewModel instances per cafe UUID so back-navigation reuses existing VMs
├── AuthenticationService  # Google + Apple Sign-In → backend login, account deletion
├── Color+Claude         # Five-color palette: claudeInk, claudeSubtle, claudeSand, claudeBackground, claudeCrail
└── Config               # baseURL (localhost:8080 for simulator, production Cloud Run URL for device)
```

### HTTP client

All network requests go through `APIClient.shared`. It automatically injects the Bearer token, throws `APIClient.APIError` on non-2xx responses (surfacing the server's `message` field), and clears the token on a 401. Never call `URLSession` directly in a ViewModel — always use `APIClient`.

Use `JSONDecoder.api` (defined in `APIClient.swift`) for models that use snake_case keys and ISO 8601 dates (`LoyaltyCard`, `LoyaltyProgram`, `ProgramStats`, `Review`, `ReviewSummary`). Use a plain `JSONDecoder()` for models that define their own `CodingKeys` (`Cafe`, `User`).

`APIClient` exposes `get`, `post`, `patch`, `delete`, and multipart upload helpers. All inject the Bearer token automatically.

### Navigation

Navigation within the Explore tab goes through `AppNavigationState.explorePath` as `ExploreDestination` values; the cafe-management (Business) tab uses `cafeManagementPath` with `CafeManagementDestination`.

```swift
enum ExploreDestination: Hashable {
    case cafe(Cafe)
    case cafeAfterCheckIn(Cafe)
    case reviews(Cafe)
    case loyaltyCard(Cafe)
    case writeReview(Cafe)
}

enum CafeManagementDestination: Hashable {
    case cafeOwnerDetail(Cafe)
    case createCafe
    case cafeDetailOwner(Cafe)
}
```

### Tab structure

`AppView` renders tabs conditionally by `authViewModel.activeMode` (a `UserMode` stored in `UserDefaults`):
- **Customer**: Explore · Check-in (Scan) · Profile · More
- **Business**: My Cafes · Check-in (QR Code) · Profile · More

The My Cafes tab (`CafeManagementView`) replaces Explore for business users. The Check-in tab shows `ScanView` (customer) or `QRCodeView` (business). The Profile tab carries the `Customer | Owner` mode picker; tapping Owner without the `BUSINESS` role opens `BusinessSignupView`. `QRCodeView` handles both dynamic and static codes; program management lives in `CafeOwnerDetailView`.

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

**Root tab screens** (Explore, Check-in, Profile, More, My Cafes) — large title, no explicit display mode needed:
```swift
.navigationTitle("Explore")
.background(Color.claudeBackground.ignoresSafeArea())
```

**Pushed detail screens** (Cafe Details, Loyalty Card, Reviews, Write a Review, Cafe Owner Detail, New Cafe) — inline title:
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


---

## tinto-android

**Stack:** Kotlin · Jetpack Compose · Material 3 · MVVM (`ViewModel` + `StateFlow`) · OkHttp · kotlinx.serialization · Credential Manager (Google Sign-In) · CameraX + ML Kit (QR scan) · ZXing (QR generation) · Coil · min SDK 26

**Build tool:** Gradle (version catalog in `gradle/libs.versions.toml`). Open in Android Studio to sync/build; there is no committed Gradle wrapper jar yet.

### Key directories

```
app/src/main/java/com/tinto/android/
├── Config.kt            # BASE_URL from BuildConfig: debug → http://10.0.2.2:8080, release → Cloud Run
├── TintoApp.kt          # Application: Prefs.init + AuthTokenStore.init
├── core/                # ApiClient (single OkHttp entry point), AuthTokenStore, Prefs, ApiJson
├── model/Models.kt      # Serializable data classes; @SerialName("vendorId") maps to cafeId
├── auth/                # AuthenticationService — Google via Credential Manager + email/password
├── checkin/CheckIn.kt   # RS256 QR-JWT verification (embedded public key) + POST /check-in
├── viewmodel/           # 1:1 ports of the iOS ViewModels
└── ui/
    ├── AppView.kt       # Mode-dependent bottom tabs + session-expiry banner
    ├── navigation/      # Routes: Cafe is passed as URL-encoded JSON nav argument
    ├── theme/           # Claude color tokens (light/dark) + ThemePreference
    ├── components/      # CardView, InfoRow, PhotoCarousel, ConfettiView, title bars
    └── screens/         # One Compose screen per iOS view
```

### Conventions (mirror tinto-ios)

- All HTTP goes through `core/ApiClient` (never OkHttp directly in a ViewModel). It injects the Bearer token, throws `ApiError` with the server's `message`, and clears the token on 401.
- Only the five Claude color tokens in `ui/theme/Color.kt` (`ink`, `subtle`, `sand`, `background`, `crail`); map new UI to these — never add tokens.
- `activityViewModel(key = "…-$cafeId")` in `ui/ViewModelHelpers.kt` ports the iOS `CafeVMStore`: per-cafe loyalty/review VMs survive back-navigation.
- Auth-gated UI observes `AuthTokenStore.tokenFlow` (analog of `@Environment(AuthTokenStore.self)`).
- Root tab screens use `LargeTitle`, pushed screens use `InlineTitleBar` — the analogs of the iOS large/inline navigation titles.

### Platform differences vs iOS

- No Sign in with Apple (no Android SDK); Google + email/password only. `GOOGLE_WEB_CLIENT_ID` in `app/build.gradle.kts` must be set to the **web** OAuth client ID or the Google button shows "not configured".
- Embedded map replaced by an "Open in Maps" `geo:` intent row (no keyless embedded map on Android).
- Mail flows (support, business signup) use `mailto:` intents; web pages open in Custom Tabs.
