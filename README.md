# Tinto

A loyalty and discovery app for coffee shops. Customers find cafes, collect stamps by scanning a QR code at checkout, and redeem rewards; cafe owners register venues, run loyalty programs, and display check-in QR codes.

This monorepo contains the iOS client and the Kotlin/Quarkus backend.

```
tinto/
├── tinto-backend/   # REST API (Quarkus, Kotlin, PostgreSQL)
└── tinto-ios/       # iOS app (SwiftUI, MVVM)
```

## Sub-projects

- **[tinto-backend](tinto-backend/README.md)** — REST API. Quarkus (Kotlin, reactive), PostgreSQL 18, Flyway, SmallRye JWT, Google Cloud Storage. Full API and DB reference in [tinto-backend/README.md](tinto-backend/README.md) and [tinto-backend/SCHEMA.md](tinto-backend/SCHEMA.md).
- **[tinto-ios](tinto-ios/TintoIOS/README.md)** — iOS app. SwiftUI, MVVM (`@Observable`), Google & Apple Sign-In, iOS 17+. Details in [tinto-ios/TintoIOS/README.md](tinto-ios/TintoIOS/README.md).

## Core concepts

- **Roles** — every account is implicitly a customer. The only stored role is `BUSINESS`, granted out of band (manual approval). Business users own cafes and manage loyalty programs. In the app, a `Customer | Owner` mode picker switches which experience is shown.
- **Check-in** — a cafe shows a Tinto-signed QR JWT. The customer scans it; the app verifies the RS256 signature locally, then `POST /check-in` re-verifies it server-side. Codes are either **dynamic** (10-minute expiry, single-use) or **static** (never expires, printable, optional per-program cooldown).
- **Loyalty** — each check-in stamps the customer's active card for that cafe. When stamps reach the program goal the card becomes redeemable; the customer redeems it in-app and a new card starts on the next check-in.
- **Reviews & photos** — customers leave 1–5★ reviews; owners attach photos. Either can be reported (App Store Guideline 1.2), which hides the content immediately pending manual moderation.

## Quick start

**Backend** (needs Java 25+ and Docker):

```bash
cd tinto-backend
# provision JWT keys (see tinto-backend/README.md) and auth client IDs first
./gradlew quarkusDev      # auto-starts Postgres via Dev Services
./gradlew test            # integration tests (Testcontainers)
```

**iOS** (needs Xcode 15+):

```bash
open tinto-ios/TintoIOS.xcodeproj   # add GoogleService-Info.plist, then Cmd+R
```

The simulator targets `http://localhost:8080`; device builds target the production backend (see `Config.swift`).

## API at a glance

| Area | Endpoints |
|------|-----------|
| Auth | `POST /auth/login` |
| Users | `GET` / `PATCH` / `DELETE /users/{id}` |
| Vendors | `GET /vendors`, `GET /vendors/{id}`, `GET /vendors/mine`, `POST /vendors`, `PATCH /vendors/{id}`, `GET /vendors/{id}/qr-token`, `* /vendors/{id}/static-qr-token[...]` |
| Photos | `GET`/`POST`/`PATCH`/`DELETE /vendors/{vendorId}/photos[/...]`, `GET .../{photoId}/content` |
| Check-in | `POST /check-in` |
| Loyalty | `POST /loyalty/programs`, `GET /loyalty/programs/{vendorId}[/all]`, `PATCH /loyalty/programs/{programId}`, `GET /loyalty/programs/{programId}/stats`, `GET /loyalty/cards/mine`, `POST /loyalty/cards/{cardId}/redeem` |
| Reviews | `GET`/`POST /vendors/{vendorId}/reviews`, `GET .../reviews/summary` |
| Reports | `POST /reports` |

See the [backend README](tinto-backend/README.md) for request/response details and auth requirements.
