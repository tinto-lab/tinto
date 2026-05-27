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

Exchange a Google or Apple ID token for a Tinto JWT. New accounts are created with the `CUSTOMER` role.

```json
// Request
{ "provider": "GOOGLE", "idToken": "eyJ..." }

// Response
{ "token": "eyJ...", "userId": "uuid", "email": "user@example.com", "userTypes": ["CUSTOMER"], "isNewUser": true }
```

`userTypes` lists all roles the account holds. `isNewUser` is `true` on first login.

Apple only sends `name` on first login — pass it as an extra field:

```json
{ "provider": "APPLE", "idToken": "eyJ...", "name": "Alice" }
```

#### `POST /users/{userId}/roles`

Add a role to the user's account (Bearer token required, own account only).

```json
// Request
{ "role": "BUSINESS" }

// Response
{ "id": "uuid", "name": "Alice", "email": "alice@example.com", "userTypes": ["CUSTOMER", "BUSINESS"] }
```

#### Vendor endpoints

| Method | Path | Auth | Description |
|--------|------|------|-------------|
| `GET` | `/vendors` | — | List all vendors, optionally filtered by `?name=<query>` |
| `GET` | `/vendors/{id}` | — | Get a single vendor by ID |
| `GET` | `/vendors/mine` | Bearer | List vendors owned by the authenticated user |
| `POST` | `/vendors` | Bearer | Create a new vendor |
| `GET` | `/vendors/{id}/qr-token` | Bearer | Generate a signed QR JWT for an owned vendor |

`GET /vendors/mine` and `GET /vendors/{id}/qr-token` require a `BUSINESS` role. The QR token is an RS256-signed JWT (10 min expiry) containing `cafeId` and `cafeName` claims, suitable for rendering as a QR code.

```json
// GET /vendors/{id}/qr-token — Response 200
{ "token": "eyJ..." }

// GET /vendors/{id}/qr-token — Error responses
// 404 — vendor not found
// 403 — authenticated user does not own the vendor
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

### Role Switching

Users can hold multiple roles (`CUSTOMER`, `BUSINESS`). The Profile tab shows a `Customer | Owner` segmented picker. Switching between roles the user already holds is instant and local (stored in `UserDefaults`). Tapping a role not yet held shows a confirmation sheet; on confirm the role is added via the backend and the app switches to it. Roles are never removed through the app.

### QR Check-In (Customer mode)

The Scan tab is only visible in Customer mode. It opens the device camera and scans for QR codes containing signed JWTs. When a code is detected, a sheet slides up showing the cafe name and a **Check In!** button. The app verifies the RS256 signature against the backend's public key before sending the token to `POST /check-in`.

On success the sheet dismisses, the app switches to the Explore tab, and navigates directly to the checked-in cafe's detail view with a confetti celebration animation.

Check-in errors (expired token, duplicate scan, wrong issuer, etc.) are returned as structured JSON and displayed verbatim in the sheet.

To generate a signed test QR code without a device:

```bash
cd tinto-backend
./gradlew :scripts:generateQR -q
open qr-checkin.png
```

### QR Code Display (Business mode)

The QR Code tab is only visible in Business mode. It fetches the authenticated user's owned venues from `GET /vendors/mine`, lets them select one from a dropdown, then requests a signed JWT from `GET /vendors/{id}/qr-token` and renders it as a QR code. The token refreshes automatically every 10 minutes before it expires.

#### `POST /check-in`

Validates a signed QR JWT and records a check-in (Bearer token required, Customer role).

```json
// Request
{ "qrToken": "eyJ..." }

// Response 200
{ "cafeId": "cafe_abc123", "checkedInAt": "2025-12-07T10:00:00Z" }

// Error responses
{ "message": "QR code has expired" }           // 400
{ "message": "QR code signature is invalid" }  // 400
{ "message": "QR code was not issued by Tinto" } // 400
{ "message": "QR code has already been used" } // 409
```
