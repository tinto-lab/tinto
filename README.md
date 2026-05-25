# Tinto

A loyalty and discovery app for coffee shops. This monorepo contains the iOS client and the Kotlin/Quarkus backend.

```
tinto/
├── tinto-backend/   # REST API (Quarkus, Kotlin, PostgreSQL)
└── tinto-ios/       # iOS app (SwiftUI, MVVM)
```

---

## tinto-backend

REST API built with Quarkus (Kotlin, reactive stack) and PostgreSQL 18.

**Tech stack:** Quarkus 3.35.4 · Kotlin · Java 25 · PostgreSQL 18 · Flyway · SmallRye JWT

### Prerequisites

- Java 25+
- Docker (for local Postgres via Dev Services and integration tests)

### Setup

**1. Configure auth providers** — edit `tinto-backend/src/main/resources/application.properties`:

```properties
tinto.auth.google.client-id=<your-google-client-id>
tinto.auth.apple.client-id=<your-apple-bundle-id>
```

**2. Generate JWT key pair:**

```bash
cd tinto-backend
openssl genrsa -out src/main/resources/privateKey.pem 2048
openssl rsa -in src/main/resources/privateKey.pem -pubout -out src/main/resources/publicKey.pem
```

Both files are git-ignored and must be provisioned on every environment.

**3. Run in dev mode:**

```bash
cd tinto-backend
./gradlew quarkusDev
```

Quarkus Dev Services automatically starts a `postgres:18-alpine` container. Flyway applies migrations on startup.

### API

#### `POST /auth/login`

Exchange a Google or Apple ID token for a Tinto JWT.

```json
// Request
{ "provider": "GOOGLE", "idToken": "eyJ...", "userType": "CUSTOMER" }

// Response
{ "token": "eyJ...", "userId": "uuid", "email": "user@example.com", "userType": "CUSTOMER", "isNewUser": true }
```

`userType` is `"CUSTOMER"` or `"BUSINESS"`. `isNewUser` is `true` when the account was just created, `false` on subsequent logins.

Apple only sends `name` on first login — pass it as an extra field on registration:

```json
{ "provider": "APPLE", "idToken": "eyJ...", "name": "Alice", "userType": "CUSTOMER" }
```

#### Vendor endpoints (Bearer token required)

| Method | Path | Description |
|--------|------|-------------|
| `GET` | `/vendors?q=cafes&name=<query>` | Search vendors by type and name |
| `GET` | `/vendors/cafes` | List all cafes |

### Dev JWT

To test authenticated endpoints locally without going through Google/Apple:

```bash
./gradlew generateToken
```

### Tests

```bash
cd tinto-backend
./gradlew test
```

Tests use Testcontainers and spin up a real PostgreSQL 18 instance — Docker must be running.

---

## tinto-ios

iOS app for browsing and discovering coffee shops.

**Tech stack:** Swift · SwiftUI · MVVM (Observation framework) · Google Sign-In SDK · iOS 17+

### Prerequisites

- Xcode 15+
- iOS 17.0+ device or simulator
- macOS 14+ (Sonoma)

### Setup

**1. Open the project:**

```bash
open tinto-ios/TintoIOS.xcodeproj
```

Xcode resolves Swift Package Manager dependencies automatically on first open.

**2. Configure Google Sign-In:**

- Create a project in [Google Cloud Console](https://console.cloud.google.com/) and enable Google Sign-In
- Download `GoogleService-Info.plist` and add it to the project (it is git-ignored — do not commit it)
- Set the reverse client ID as a URL scheme in the Xcode target's Info tab

**3. Point to the backend** — edit `tinto-ios/TintoIOS/Config.swift`:

```swift
static let baseURL = "http://<your-host>:8080"
```

**4. Build and run** — select a simulator and press `Cmd+R`.

### Architecture

MVVM with Swift's `@Observable` framework. Views inject view models via `@Environment`. All async work uses Swift concurrency (`async/await`).

```
TintoIOS/
├── TintoIOSApp.swift                  # App entry point
├── AuthenticationService.swift        # Google Sign-In + backend auth
├── AuthTokenStore.swift               # JWT storage
├── Config.swift                       # Base URL config
├── Views/
│   ├── AppView.swift                  # Root tab view
│   ├── ProfileView.swift              # Sign-in / sign-up / account
│   ├── ExploreView.swift              # Cafe browsing
│   ├── CafeDetailView.swift           # Cafe detail
│   └── CardView.swift                 # Reusable card component
├── ViewModels/
│   ├── AuthenticationViewModel.swift  # Auth state (@Observable)
│   ├── ExploreViewModel.swift         # Cafe list state
│   └── ProfileViewModel.swift        # Profile state
└── Models/
    ├── User.swift
    └── Cafe.swift
```
