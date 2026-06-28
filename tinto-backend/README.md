# Tinto Backend

REST API backend for the Tinto loyalty app. Built with Quarkus (Kotlin, reactive stack) and PostgreSQL 18.

## Tech Stack

- **Runtime**: Quarkus 3.x, Kotlin, Java 25
- **HTTP**: `quarkus-rest` (reactive, Vert.x-based)
- **Database**: PostgreSQL 18, `quarkus-reactive-pg-client` (no ORM — rows mapped manually)
- **Migrations**: Flyway (`V1`–`V4`)
- **Auth**: Google & Apple Sign-In (ID token exchange → own RS256 JWT via SmallRye JWT)
- **Storage**: Google Cloud Storage; local dev/tests use `fsouza/fake-gcs-server` via Testcontainers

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

Quarkus Dev Services automatically starts a `postgres:18-alpine` container — no manual Docker setup needed. Flyway applies migrations on startup. In dev mode a `fsouza/fake-gcs-server` container starts automatically for photo uploads; uploaded files live in the container and are lost when it stops.

## Roles

Every account is implicitly a **customer**. The only stored role is `BUSINESS`, which is granted out of band (manual approval — no API endpoint adds it). A user with the `BUSINESS` role may own cafes and manage loyalty programs. The `roles` array in API responses lists only the elevated roles the account holds; an empty array means a plain customer.

## API

### Authentication

**`POST /auth/login`**

Exchange a Google or Apple ID token for a Tinto JWT. New accounts are created with no elevated roles (plain customer).

```json
// Request
{ "provider": "GOOGLE", "idToken": "eyJ..." }

// Response
{ "token": "eyJ...", "userId": "uuid", "email": "user@example.com", "name": null, "roles": [], "isNewUser": true }
```

`roles` lists the elevated roles the account holds (e.g. `["BUSINESS"]`). `isNewUser` is `true` when the account was just created.

> **Apple note:** Apple only shares the user's email on the first sign-in. If a returning Apple user is unknown and no email is shared, login returns `400` with a message instructing the user to remove Tinto from Sign in with Apple and try again.

Use the returned `token` as a Bearer token on all subsequent requests.

### Users

All `/users` endpoints require `Authorization: Bearer <token>` and only operate on the caller's own account (JWT subject must match `{userId}`, else `403`).

**`GET /users/{userId}`** — Return the user's own profile.

```json
{ "id": "uuid", "email": "alice@example.com", "name": "Alice", "roles": ["BUSINESS"] }
```

**`PATCH /users/{userId}`** — Update the display name. The name is trimmed; blank or longer than 100 characters returns `400`.

```json
// Request
{ "name": "Alice" }

// Response — same shape as GET /users/{userId}
```

**`DELETE /users/{userId}`** — Delete the account. Optional query param `?appleCode=<code>` revokes the Apple token first. All photos of cafes the user owns are removed from storage, then the user row is deleted (cascades remove roles, ownership, check-ins, cards, reviews). Returns `204`.

### Check-In

**`POST /check-in`**

Validate a signed QR JWT and record a check-in. Requires `Authorization: Bearer <token>`.

```json
// Request
{ "qrToken": "eyJ..." }

// Response 200
{ "cafeId": "uuid", "checkedInAt": "2025-12-07T10:00:00Z" }
```

The backend re-verifies the RS256 signature against `publicKey.pem` and checks the `iss` claim (`"tinto"`). There are two kinds of QR token:

- **Dynamic** (default, from `GET /vendors/{id}/qr-token`) — carries an `exp` claim and a one-time `jti`. Expiry is enforced; replay is blocked by a `UNIQUE` constraint on `qr_jti`.
- **Static** (`type: "static"`, from `POST /vendors/{id}/static-qr-token`) — never expires. The token's `jti` is checked against the vendor's currently stored static `jti`; if it doesn't match (the owner rotated it) the check-in is rejected. Each scan records its own fresh `jti`, so the same printed code can be reused. If the program defines a cooldown (`staticQrCooldownHours > 0`), a customer who checked in within that window is rejected.

If the vendor's loyalty program is archived and the customer has no existing active card, the check-in is rejected entirely (visit not recorded). Otherwise the check-in stamps the customer's active loyalty card, creating one if needed.

All errors are returned as structured JSON `{ "message": "..." }`:

| Status | Message |
|--------|---------|
| 400 | `QR code is not valid` |
| 400 | `QR code signature is invalid` |
| 400 | `QR code was not issued by Tinto` |
| 400 | `QR code has expired` |
| 400 | `QR code is missing required fields` |
| 400 | `Loyalty program has been deactivated` |
| 409 | `QR code has already been used` (dynamic token replay) |
| 410 | `This QR code is no longer valid. Please ask the barista for the current code.` (stale static token) |
| 429 | `You've already checked in recently. Please wait before trying again.` (static cooldown) |

### Vendors

| Method | Path | Auth | Description |
|--------|------|------|-------------|
| `GET` | `/vendors` | — | List all vendors; filter by name with `?name=<query>` |
| `GET` | `/vendors/{id}` | — | Get a single vendor by ID (404 if not found) |
| `GET` | `/vendors/mine` | Bearer | List vendors owned by the authenticated user |
| `POST` | `/vendors` | Bearer | Create a vendor; the caller becomes its owner |
| `PATCH` | `/vendors/{id}` | Bearer (owner) | Update vendor info; 403 if not owner, 404 if not found |
| `GET` | `/vendors/{id}/qr-token` | Bearer (owner) | Generate a dynamic QR JWT (10 min expiry) |
| `GET` | `/vendors/{id}/static-qr-token` | Bearer (owner) | Get the current static QR token (404 if static QR not enabled) |
| `POST` | `/vendors/{id}/static-qr-token` | Bearer (owner) | Enable static QR and return its token (creates a `jti` if none exists) |
| `POST` | `/vendors/{id}/static-qr-token/regenerate` | Bearer (owner) | Rotate the static `jti`, invalidating any printed code, and return a fresh token |
| `DELETE` | `/vendors/{id}/static-qr-token` | Bearer (owner) | Disable static QR; returns the updated vendor |

A vendor JSON object:

```json
{
  "id": "uuid", "name": "The Daily Grind",
  "instagramUrl": null, "email": null, "phoneNumber": null,
  "latitude": 52.5, "longitude": 13.4, "country": "DE", "address": "...",
  "createdAt": "...", "hasActiveLoyaltyProgram": true, "staticQrEnabled": false
}
```

`POST` / `PATCH` accept `name`, `latitude`, `longitude`, `country`, `address`, and optional `instagramUrl`, `email`, `phoneNumber`. On create these are all required except the optional contact fields. The QR token endpoints return `{ "token": "eyJ..." }`. Tokens carry `cafeId`, `cafeName`, `jti`, and `iss=tinto`.

### Vendor Photos

| Method | Path | Auth | Description |
|--------|------|------|-------------|
| `GET` | `/vendors/{vendorId}/photos` | — | List photos for a vendor, oldest first |
| `GET` | `/vendors/{vendorId}/photos/{photoId}/content` | — | Stream the raw image bytes |
| `POST` | `/vendors/{vendorId}/photos` | Bearer (owner) | Upload a new photo |
| `PATCH` | `/vendors/{vendorId}/photos/{photoId}` | Bearer (owner) | Replace a photo's file |
| `DELETE` | `/vendors/{vendorId}/photos/{photoId}` | Bearer (owner) | Delete a photo |

Write endpoints return `403` if the user does not own the vendor and `404` if the vendor or photo is not found.

Upload is `multipart/form-data` with field name `photo`:

```json
// Response 201
{
  "id": "uuid",
  "vendorId": "uuid",
  "url": "http://<host>/vendors/<vendorId>/photos/<id>/content",
  "contentType": "image/jpeg",
  "fileSize": 204800,
  "createdAt": "2025-12-07T10:00:00Z"
}
```

The `url` field always points back to this backend's `/content` endpoint (host derived from the incoming request) — never directly to the storage provider. `PATCH` deletes the old file and keeps the same `url` (it is tied to the photo ID, not the file).

**Storage config** (production):

```properties
%prod.tinto.storage.gcs.project-id=<gcp-project-id>
%prod.tinto.storage.gcs.bucket=<bucket-name>
%prod.tinto.storage.gcs.public-url-prefix=https://storage.googleapis.com/<bucket-name>
```

The backend uses [Application Default Credentials](https://cloud.google.com/docs/authentication/application-default-credentials) in production.

### Loyalty

| Method | Path | Auth | Description |
|--------|------|------|-------------|
| `POST` | `/loyalty/programs` | Bearer (owner) | Create a loyalty program for an owned vendor |
| `GET` | `/loyalty/programs/{vendorId}` | — | Get the current (newest) program (404 if none) |
| `GET` | `/loyalty/programs/{vendorId}/all` | Bearer (owner) | List all programs for a vendor, newest first |
| `PATCH` | `/loyalty/programs/{programId}` | Bearer (owner) | Archive/restore and/or set the static-QR cooldown |
| `GET` | `/loyalty/programs/{programId}/stats` | Bearer (owner) | Card counts for a program |
| `GET` | `/loyalty/cards/mine` | Bearer | The customer's loyalty cards |
| `POST` | `/loyalty/cards/{cardId}/redeem` | Bearer | Redeem a completed card |

**`POST /loyalty/programs`**

```json
// Request — cooldownHours is optional (default 0 = no cooldown)
{ "vendorId": "uuid", "goalCount": 10, "cooldownHours": 4 }

// Response 200
{ "id": "uuid", "vendorId": "uuid", "goalCount": 10, "active": true, "createdAt": "...", "staticQrCooldownHours": 4 }
```

Creating a new program does not invalidate existing cards — they stay bound to the program they were created under.

**`PATCH /loyalty/programs/{programId}`** — Archive/restore (`active`) and optionally update the static-QR cooldown (`cooldownHours`). Archived programs stop issuing new cards; existing active cards can still be stamped and redeemed.

```json
// Request — both fields optional
{ "active": false, "cooldownHours": 6 }

// Response 200 — the updated program
```

**`GET /loyalty/programs/{programId}/stats`**

```json
{ "activeCount": 3, "redeemableCount": 1, "redeemedCount": 12 }
```

**`GET /loyalty/cards/mine`** — Optional filters:
- `?vendorId=<uuid>` — limit to one vendor
- `?status=active&status=redeemable` — repeated param, one or more of `active`, `redeemable`, `redeemed`; invalid values return `400`. No `status` param returns all statuses including `redeemed`.

```json
// Response 200
[{
  "id": "uuid", "customerId": "uuid", "vendorId": "uuid", "programId": "uuid",
  "goalCount": 10, "stampCount": 3, "status": "active",
  "createdAt": "...", "programStartedAt": "..."
}]
```

`programStartedAt` is the `created_at` of the program the card is bound to.

**`POST /loyalty/cards/{cardId}/redeem`** — Mark a `redeemable` card as `redeemed`. Returns `400` if the card is not `redeemable`, `403` if it belongs to another user, `404` if it does not exist.

Each `POST /check-in` stamps the customer's active card for the vendor (creating one bound to the newest program if none exists). When `stamp_count` reaches `goal_count` the card moves to `redeemable`.

### Reviews

| Method | Path | Auth | Description |
|--------|------|------|-------------|
| `GET` | `/vendors/{vendorId}/reviews` | — | List reviews for a vendor, newest first |
| `GET` | `/vendors/{vendorId}/reviews/summary` | — | Average rating and total count |
| `POST` | `/vendors/{vendorId}/reviews` | Bearer | Submit a review |

```json
// POST request
{ "rating": 4, "comment": "Great espresso!" }

// Response 201
{ "id": "uuid", "vendorId": "uuid", "customerId": "uuid", "reviewerName": "Alice", "rating": 4, "comment": "Great espresso!", "createdAt": "..." }
```

`rating` must be an integer 1–5; `comment` is optional. `reviewerName` is snapshotted from the user's name at submission time. Any authenticated user may submit multiple reviews per vendor. Reviews that have been reported (see below) are filtered out of the list and summary.

### Content Reports

**`POST /reports`** — Report a review or photo as objectionable (App Store Guideline 1.2). Requires `Authorization: Bearer <token>`.

```json
// Request
{ "contentType": "REVIEW", "contentId": "uuid", "reason": "SPAM", "details": "optional" }
```

`contentType` is `REVIEW` or `PHOTO`. `reason` is one of `SPAM`, `HARASSMENT`, `HATE`, `SEXUAL`, `VIOLENCE`, `OFF_TOPIC`, `OTHER`. A single report hides the content immediately (filtered from all read paths) pending manual moderation. Reports are deduped per user (a duplicate returns `200` with no new row; the first returns `201`). Reporting your own content returns `400`; reporting content that doesn't exist returns `404`. Un-hiding is manual via the database for v1.

## Dev tools

```bash
./gradlew :scripts:generateToken -q   # print a JWT for Bearer-authed calls
./gradlew :scripts:generateQR -q      # write qr-checkin.png (dynamic check-in token)
open qr-checkin.png
```

Scan `qr-checkin.png` with the iOS app (Customer mode) to test the check-in flow end to end. The token is signed with `privateKey.pem` (RS256); the iOS app verifies it against the PKCS#1 form of `publicKey.pem`.

## Running Tests

Tests use Testcontainers and spin up real containers automatically — Docker must be running.

| Container | Purpose |
|-----------|---------|
| `postgres:18-alpine` | Integration database (all tests) |
| `fsouza/fake-gcs-server` | GCS emulator for photo upload tests |

```bash
./gradlew test
```

Each test class truncates relevant tables in `@BeforeEach`. Photo upload tests additionally declare `@QuarkusTestResource(FakeGcsTestResource::class)`.

## Database

The schema is applied by Flyway at startup. See [SCHEMA.md](SCHEMA.md) for the full table reference. Migrations:

- `V1__schema.sql` — core tables (users, roles, vendors, loyalty, check-ins, reviews, photos, content reports)
- `V2__user_name_and_review_snapshot.sql` — `users.name`, `vendor_reviews.reviewer_name`
- `V3__static_qr.sql` — `vendors.static_qr_enabled`, `vendor_static_qr` table, `loyalty_programs.static_qr_cooldown_hours`
- `V4__vendor_owners.sql` — `vendor_owners` join table (replaces `vendors.owner_id`; enables multiple owners per vendor)
