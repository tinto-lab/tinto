# Tinto iOS

iOS app for discovering and exploring coffee shops.

**Tech stack:** Swift · SwiftUI · MVVM (`@Observable`) · Google Sign-In SDK · iOS 17+

## Prerequisites

- Xcode 15+
- iOS 17.0+ device or simulator
- macOS 14+ (Sonoma)

## Setup

**1. Open the project:**

```bash
open tinto-ios/TintoIOS.xcodeproj
```

Xcode resolves Swift Package Manager dependencies automatically on first open.

**2. Configure Google Sign-In:**

- Create a project in [Google Cloud Console](https://console.cloud.google.com/) and enable Google Sign-In
- Download `GoogleService-Info.plist` and add it to the Xcode target (it is git-ignored — do not commit it)
- Set the reverse client ID as a URL scheme in the Xcode target's Info tab

**3. Point to the backend** — edit `Config.swift`:

```swift
static let baseURL = "http://<your-host>:8080"
```

**4. Build and run** — select a simulator and press `Cmd+R`.

## Project Structure

```
TintoIOS/
├── TintoIOSApp.swift                  # App entry point
├── AppNavigationState.swift           # Shared nav state: selectedTab + explorePath + vendorManagementPath
├── AuthenticationService.swift        # Google Sign-In + backend auth
├── AuthTokenStore.swift               # JWT storage
├── APIClient.swift                    # Shared HTTP client (get/post/patch) + JSONDecoder.api
├── CafeVMStore.swift                  # Per-cafe VM cache (LoyaltyCardViewModel + ReviewViewModel)
├── Config.swift                       # Base URL config (simulator vs device)
├── Color+Ghibli.swift                 # Ghibli-themed color palette extension
├── Views/
│   ├── AppView.swift                  # Root tab view — Customer: Explore/Scan/Profile; Business: Vendors/QRCode/Profile
│   ├── ProfileView.swift              # Sign-in / account / role switching
│   ├── ExploreView.swift              # Cafe browsing + navigation stack
│   ├── CafeDetailView.swift           # Cafe detail + action buttons (Write a Review, My Loyalty Card) + review row
│   ├── LoyaltyCardView.swift          # Full-screen loyalty card (wallet-style card tile, slide-to-redeem, past rewards)
│   ├── ReviewsView.swift              # Pushed view: review list for a vendor
│   ├── WriteReviewView.swift          # Sheet: star picker + comment + submit
│   ├── ConfettiView.swift             # CAEmitterLayer confetti burst
│   ├── ScanView.swift                 # QR scan + check-in (Customer only)
│   ├── QRCodeView.swift               # QR code display + refresh (Business only)
│   ├── VendorManagementView.swift     # Vendor list (Business only — replaces Explore tab)
│   ├── CreateVendorView.swift         # Form to register a new venue (name, contact, location)
│   ├── VendorDetailView.swift         # All loyalty programs for a vendor; per-program stats, archive/restore, create new program
│   └── CardView.swift                 # Reusable card component
├── ViewModels/
│   ├── AuthenticationViewModel.swift  # Auth state + active role (@Observable)
│   ├── ExploreViewModel.swift         # Cafe list state
│   ├── ProfileViewModel.swift         # Role management (add role)
│   ├── QRCodeViewModel.swift          # QR token fetching + auto-refresh
│   ├── LoyaltyCardViewModel.swift     # Loyalty card loading + redeem action
│   ├── ReviewViewModel.swift          # Review summary, list fetching, submit
│   ├── VendorManagementViewModel.swift # Owned vendor list
│   ├── VendorDetailViewModel.swift    # Program list, archive/restore, per-program stats map
│   └── CreateVendorViewModel.swift   # Vendor creation form state + CoreLocation
└── Models/
    ├── User.swift
    ├── Cafe.swift
    ├── Vendor.swift                   # id, name + optional address/country/email/phoneNumber/instagramUrl/lat/lon
    ├── LoyaltyProgram.swift           # id, vendorId, goalCount, active, createdAt
    ├── LoyaltyCard.swift
    ├── ProgramStats.swift             # activeCount / redeemableCount / redeemedCount
    └── Review.swift                   # Review + ReviewSummary Codable structs
```

## Architecture

MVVM with Swift's `@Observable` framework. Views inject view models via `@Environment`. All async work uses Swift concurrency (`async/await`).

`AppNavigationState` is an `@Observable` class injected into the environment at the root. It owns the active tab (`selectedTab: AppTab`), the Explore stack (`explorePath: [ExploreDestination]`), and the Vendor Management stack (`vendorManagementPath: [VendorManagementDestination]`), enabling cross-tab navigation — for example, a successful check-in on the Scan tab switches to the Explore tab and pushes the cafe's detail view.

## Authentication

Sign-in is handled in the **Profile tab** via Google Sign-In. On first login the backend creates the account (`isNewUser: true`); subsequent logins return the existing account. The JWT is stored in `AuthTokenStore` and attached to all authenticated requests.

New accounts are created with the `CUSTOMER` role by default.

## QR Check-In (Customer mode)

The **Scan tab** is visible only when the active role is `CUSTOMER`. It opens the camera via VisionKit's `DataScannerViewController` and listens for QR codes.

When a QR code is detected, scanning pauses and a sheet slides up showing the cafe name and a **Check In!** button. Tapping it:

1. Verifies the JWT signature using RS256 (RSA-SHA256) against the backend's public key, which is embedded in the app in PKCS#1 format.
2. POSTs the token to `POST /check-in` with a `Bearer` auth header.
3. On success: fetches the full cafe details from `GET /vendors/{id}`, then switches to the Explore tab and navigates to `CafeDetailView` with a confetti celebration animation.

Cancelling or encountering an error dismisses the sheet and resumes scanning.

**Error states shown in the sheet:**

| Source | Error |
|--------|-------|
| Client (malformed JWT) | "The QR code does not contain a valid token." |
| Client (bad signature) | "QR code signature is invalid." |
| Server | Message from `{ "message": "..." }` response body verbatim (e.g. "QR code has expired", "QR code has already been used") |

Server errors are decoded from the JSON response body and displayed directly — no hardcoded strings for server-side failures.

To generate test QR codes see the backend dev tools section.

## Vendor Management (Business mode)

The **Vendors tab** replaces the Explore tab when the active role is `BUSINESS`. It lists all vendors owned by the authenticated user (`GET /vendors/mine`). A `+` toolbar button (and a CTA on the empty state) opens `CreateVendorView`, a form for registering a new venue — name (required), Instagram URL, email, phone, address, country, and optional GPS location via `CLLocationManager`. On save it calls `POST /vendors` and navigates directly into the new vendor's detail.

Tapping a vendor pushes `VendorDetailView`, which shows all loyalty programs for that vendor (fetched from `GET /loyalty/programs/{vendorId}/all`), newest first. Each program row shows:

- Goal count and creation date
- Active / Archived badge
- Per-program card counts (active, redeemable, redeemed) from `GET /loyalty/programs/{programId}/stats`
- Archive or Restore inline button (`PATCH /loyalty/programs/{programId}`)

A `+` toolbar button opens a sheet to create a new program (`POST /loyalty/programs`). Creating a new program never modifies an existing one — each program is immutable once created.

## QR Code Display (Business mode)

The **QR Code tab** is visible only when the active role is `BUSINESS`. It fetches the authenticated user's vendors from `GET /vendors/mine`, lets them select one from a dropdown (if they own more than one), then fetches a signed JWT from `GET /vendors/{id}/qr-token` and renders it as a QR code.

Tokens are valid for 10 minutes. After each successful fetch, the app schedules a one-shot 9-minute timer to request a fresh token — keeping the displayed code valid without manual intervention. A manual **Refresh** button is also available.

## Loyalty Cards (Customer mode)

`CafeDetailView` shows a **My Loyalty Card** button next to **Write a Review** for authenticated customers. A sky-blue badge dot appears on the button when a reward is redeemable. Tapping it pushes `LoyaltyCardView`.

`LoyaltyCardView` loads the customer's cards for that vendor via `GET /loyalty/cards/mine?vendorId=` (no status filter — returns all). Cards are displayed as Apple Wallet-style tiles (`LoyaltyCardTile`) with a credit-card aspect ratio:

- **Active card** — stamp grid with filled/outlined coffee cup icons; bottom bar shows "Since [Month Year] · N stamps to go" where the date is the program's creation date (`programStartedAt`)
- **Redeemable card** — same stamp grid (fully filled); bottom bar replaced by a slide-to-unlock bar ("Reward ready. Slide to redeem"). Dragging the thumb past 90% of the bar width calls `POST /loyalty/cards/{cardId}/redeem`; releasing early snaps the thumb back. A spinner replaces the thumb while the request is in flight — the card only moves to Past Rewards once the server confirms.
- **Past Rewards** — redeemed cards are shown below in a dimmed style with "Since [Month Year] · Redeemed ✓"

`CafeDetailView` pre-loads `GET /loyalty/cards/mine?vendorId=X&status=active&status=redeemable` (badge needs only live cards). `LoyaltyCardView` re-fetches with no status filter when it appears, overwriting the badge-scoped data with full history.

`LoyaltyCard` decodes `programStartedAt: Date` from the ISO 8601 response field. The decoder in `LoyaltyCardViewModel` uses a custom `dateDecodingStrategy` with `ISO8601DateFormatter` (`.withInternetDateTime` + `.withFractionalSeconds`).

## Reviews

`CafeDetailView` shows a two-column review summary row below the cafe title — `★ 4.9 | 39 reviews` (or `★ - | 0 reviews` when none exist). Tapping it navigates to `ReviewsView`, which lists all reviews with reviewer name, star rating, date, and optional comment.

A **Write a Review** chip is always visible on the detail page. Tapping it opens `WriteReviewView` as a sheet, where the customer selects a star rating (1–5, required) and optionally adds a comment. Any authenticated user may submit a review; multiple reviews per vendor are allowed.

After a successful submission the review list and summary update automatically.

## Mode Switching

Every user is implicitly a customer; `BUSINESS` is an elevated role granted via approval (see `User.roles` / `User.isBusiness`). The Profile tab shows a segmented picker (`Customer | Owner`) that controls the **active mode** (`UserMode`) — which mode the app runs in. Switching mode is a local, instant state change stored in `UserDefaults`; no API call is made.

If the user taps "Owner" without the BUSINESS role, the in-app business signup sheet (`BusinessSignupView`) appears so they can apply. The role is granted out of band (manual approval), after which the app picks it up on the next user refresh.

`AuthenticationViewModel` holds both `currentUser` (roles from the backend) and `activeMode` (the locally selected mode).
