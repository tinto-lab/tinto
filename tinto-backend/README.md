# Tinto Backend

REST API backend for the Tinto loyalty program. Built with Quarkus (Kotlin, reactive stack) and PostgreSQL 18.

## Tech Stack

- **Runtime**: Quarkus 3.35.4, Kotlin 2.3.21, Java 25
- **HTTP**: `quarkus-rest` (reactive, Vert.x-based)
- **Database**: PostgreSQL 18, `quarkus-reactive-pg-client`
- **Migrations**: Flyway
- **Auth**: Google & Apple Sign-In (ID token exchange → own JWT via SmallRye JWT)

## Prerequisites

- Java 25+
- Docker (for local Postgres and tests)

## Setup

### 1. Configure application properties

Edit `src/main/resources/application.properties` and fill in:

```properties
tinto.auth.google.client-id=<your-google-client-id>
tinto.auth.apple.client-id=<your-apple-bundle-id>
```

### 2. Generate JWT key pair

```bash
openssl genrsa -out src/main/resources/privateKey.pem 2048
openssl rsa -in src/main/resources/privateKey.pem -pubout -out src/main/resources/publicKey.pem
```

Both files are git-ignored and must be provisioned on every environment.

### 3. Run in dev mode

```bash
./gradlew quarkusDev
```

Quarkus Dev Services automatically starts a `postgres:18-alpine` container on the first run — no manual Docker setup needed. Flyway applies migrations on startup.

## API

### Authentication

**`POST /auth/login`**

Exchange a Google or Apple ID token for a Tinto JWT. New accounts default to the `CUSTOMER` role.

```json
// Request
{ "provider": "GOOGLE", "idToken": "eyJ..." }

// Response
{ "token": "eyJ...", "userId": "uuid", "email": "user@example.com", "userTypes": ["CUSTOMER"], "isNewUser": true }
```

`userTypes` lists all roles the account currently holds. `isNewUser` is `true` when the account was just created, `false` on subsequent logins.

> **Apple note:** Apple only sends `name` on the first login. Pass it as an extra field on registration:
> `{ "provider": "APPLE", "idToken": "eyJ...", "name": "Alice" }`

Use the returned `token` as a Bearer token on all subsequent requests.

### User Roles

All role endpoints require `Authorization: Bearer <token>`. Users can only modify their own roles (JWT subject must match `{userId}`).

**`POST /users/{userId}/roles`**

Add a role to the user's account.

```json
// Request
{ "role": "BUSINESS" }

// Response
{ "id": "uuid", "name": "Alice", "email": "alice@example.com", "userTypes": ["CUSTOMER", "BUSINESS"] }
```

Valid roles: `CUSTOMER`, `BUSINESS`.

**`DELETE /users/{userId}/roles/{role}`**

Remove a role from the user's account. Returns `400` if it would leave the account with no roles.

```json
// Response
{ "id": "uuid", "name": "Alice", "email": "alice@example.com", "userTypes": ["CUSTOMER"] }
```

### Check-In

**`POST /check-in`**

Validate a signed QR JWT and record a check-in. Requires `Authorization: Bearer <token>` (Customer role).

```json
// Request
{ "qrToken": "eyJ..." }

// Response 200
{ "cafeId": "cafe_abc123", "checkedInAt": "2025-12-07T10:00:00Z" }
```

All errors are returned as structured JSON `{ "message": "..." }`:

| Status | Message |
|--------|---------|
| 400 | `QR code is not valid` |
| 400 | `QR code signature is invalid` |
| 400 | `QR code was not issued by Tinto` |
| 400 | `QR code has expired` |
| 400 | `QR code is missing required fields` |
| 400 | `Loyalty program has been deactivated` |
| 409 | `QR code has already been used` |

The backend re-verifies the RS256 signature, checks the `iss` claim (`"tinto"`), validates expiry, and enforces one-use via a `UNIQUE` constraint on the JWT `jti`. If the vendor's loyalty program is archived and the customer has no existing active card, the check-in is rejected entirely (visit not recorded).

### Vendors

All vendor endpoints are public except where noted.

| Method | Path | Auth | Description |
|--------|------|------|-------------|
| `GET` | `/vendors` | — | List all vendors; filter by name with `?name=<query>` |
| `GET` | `/vendors/{id}` | — | Get a single vendor by ID (404 if not found) |
| `GET` | `/vendors/mine` | Bearer | List vendors owned by the authenticated user |
| `POST` | `/vendors` | Bearer | Create a new vendor |
| `PATCH` | `/vendors/{id}` | Bearer (owner) | Update vendor info; 403 if not owner, 404 if not found |
| `GET` | `/vendors/{id}/qr-token` | Bearer | Generate a signed QR JWT for an owned vendor (403 if not owner) |

### Loyalty

**`POST /loyalty/programs`** — Create a loyalty program for an owned vendor (Bearer, owner only).

```json
// Request
{ "vendorId": "uuid", "goalCount": 10 }

// Response 200
{ "id": "uuid", "vendorId": "uuid", "goalCount": 10, "active": true, "createdAt": "..." }
```

Creating a new program does not invalidate existing active cards — they remain bound to the program they were created under.

**`GET /loyalty/programs/{vendorId}`** — Get the current (newest) loyalty program for a vendor. Returns `404` if none exists.

**`PATCH /loyalty/programs/{programId}`** — Archive or restore a program (Bearer, owner only). Archived programs stop issuing new cards; existing active cards can still be stamped and redeemed.

```json
// Request
{ "active": false }

// Response 200
{ "id": "uuid", "vendorId": "uuid", "goalCount": 10, "active": false, "createdAt": "..." }
```

Returns `403` if the authenticated user does not own the vendor, `404` if the program does not exist.

**`GET /loyalty/programs/{vendorId}/all`** — List all loyalty programs for a vendor, newest first (Bearer, owner only). Returns an empty array if none exist.

**`GET /loyalty/programs/{programId}/stats`** — Get card counts for a specific program by its ID (Bearer, owner only). Returns `404` if the program does not exist.

```json
// Response 200
{ "activeCount": 3, "redeemableCount": 1, "redeemedCount": 12 }
```

**`GET /loyalty/cards/mine`** — Get the authenticated customer's loyalty cards. Optional filters:
- `?vendorId=<uuid>` — limit to one vendor
- `?status=active&status=redeemable` — repeated param, filter by one or more statuses (valid values: `active`, `redeemable`, `redeemed`); invalid values return `400`. Default (no `status` param) returns all statuses including `redeemed`.

```json
// Response 200
[{
  "id": "uuid", "vendorId": "uuid", "programId": "uuid",
  "goalCount": 10, "stampCount": 3, "status": "active",
  "createdAt": "...", "programStartedAt": "..."
}]
```

`programStartedAt` is the `created_at` of the loyalty program the card is bound to — use it to identify which program generation the card belongs to.

**`POST /loyalty/cards/{cardId}/redeem`** — Mark a `redeemable` card as `redeemed`. Returns `400` if the card is not in `redeemable` state, `403` if it belongs to a different user.

Each `POST /check-in` automatically stamps the customer's active loyalty card for the vendor in the QR token. If no active card exists one is created (bound to the newest program). When the stamp count reaches the goal the card moves to `redeemable` state.

### Reviews

| Method | Path | Auth | Description |
|--------|------|------|-------------|
| `GET` | `/vendors/{vendorId}/reviews` | — | List reviews for a vendor, newest first |
| `GET` | `/vendors/{vendorId}/reviews/summary` | — | Average rating and total count |
| `POST` | `/vendors/{vendorId}/reviews` | Bearer | Submit a review |

**`POST /vendors/{vendorId}/reviews`** — Any authenticated user may submit a review. Multiple reviews per vendor are allowed.

```json
// Request
{ "rating": 4, "comment": "Great espresso!" }

// Response 201
{ "id": "uuid", "vendorId": "uuid", "customerId": "uuid", "reviewerName": "Alice", "rating": 4, "comment": "Great espresso!", "createdAt": "..." }
```

`rating` must be an integer 1–5. `comment` is optional.

## Dev tools

### Generate a JWT token for authenticated API calls

```bash
./gradlew :scripts:generateToken -q
```

Copy the printed token and use it as `Authorization: Bearer <token>` in your HTTP client.

### Generate a signed check-in QR code

Produces `qr-checkin.png` in the project root — scan it with the iOS app (Customer mode) to test the check-in flow end-to-end.

```bash
./gradlew :scripts:generateQR -q
open qr-checkin.png
```

The token is signed with `privateKey.pem` using RS256. The iOS app verifies the signature against the PKCS#1 form of `publicKey.pem`.

### Generate an invalid QR code (signature verification testing)

```bash
JWT=$(./gradlew :scripts:generateQR -q | grep "JWT:" | cut -d' ' -f2)
INVALID_JWT="${JWT%?}X"
python3 -c "import qrcode; qrcode.make('$INVALID_JWT').save('qr-invalid.png')"
open qr-invalid.png
```

Scanning this should show "QR code signature is invalid." in the app.

## Running Tests

Tests use Testcontainers and spin up a real PostgreSQL 18 instance automatically. Docker must be running.

```bash
./gradlew test
```

## Database

The full schema lives in a single migration file: `src/main/resources/db/migration/V1__schema.sql`. Flyway applies it at startup (`migrate-at-start=true`). A human-readable schema reference is in `SCHEMA.md`.

| Table | Description |
|-------|-------------|
| `users` | Registered users, keyed by OAuth provider + subject ID. Primary key is UUID v7 (time-ordered). |
| `user_roles` | Join table linking users to their roles (`CUSTOMER`, `BUSINESS`). A user always has at least one role; new accounts are seeded with `CUSTOMER`. |
| `check_ins` | One row per check-in. `qr_jti` has a `UNIQUE` constraint to prevent replay attacks. `expires_at` mirrors the JWT `exp` claim. |
| `loyalty_programs` | One row per program per vendor. Multiple programs can exist; the newest (by `created_at`) is the current one. `is_active` (`BOOLEAN DEFAULT true`) controls whether new cards can be issued — archived programs (`is_active = false`) stop issuing new cards but allow existing ones to complete. |
| `loyalty_cards` | One card per customer per program lifecycle. `status` is `active` → `redeemable` → `redeemed`. Cards are bound to the program at creation; a new card is created on the next check-in after a card becomes redeemable. |
| `vendor_reviews` | Customer reviews for vendors. Each row stores `vendor_id`, `customer_id`, `rating` (1–5), and an optional `comment`. Multiple reviews per customer per vendor are allowed. |
