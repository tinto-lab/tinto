# Tinto iOS

iOS app for discovering coffee shops and collecting loyalty stamps.

**Tech stack:** Swift · SwiftUI · MVVM (`@Observable`) · Google Sign-In SDK · Sign in with Apple · iOS 17+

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
- Download `GoogleService-Info.plist` and add it to the Xcode target (git-ignored — do not commit it)
- Set the reverse client ID as a URL scheme in the Xcode target's Info tab

**3. Backend URL** — `Config.swift` selects automatically: the simulator uses `http://localhost:8080`, device builds use the production Cloud Run URL. Edit `Config.swift` to change either.

**4. Build and run** — select a simulator and press `Cmd+R`.

## Project Structure

```
TintoIOS/
├── TintoIOSApp.swift              # App entry point
├── AppNavigationState.swift       # Shared nav state: selectedTab + explorePath + cafeManagementPath
├── AuthenticationService.swift    # Google / Apple Sign-In + backend auth, account deletion
├── AuthTokenStore.swift           # JWT storage (UserDefaults-backed)
├── APIClient.swift                # Shared HTTP client (get/post/patch/delete + multipart) + JSONDecoder.api
├── CafeVMStore.swift              # Per-cafe VM cache (LoyaltyCardViewModel + ReviewViewModel)
├── Config.swift                   # Base URL (simulator → localhost, device → production)
├── Color+Claude.swift             # Color palette extension
├── DecodingError+UserFacing.swift # Maps errors to user-facing messages
├── PreviewMocks.swift             # SwiftUI preview fixtures
├── Views/
│   ├── AppView.swift              # Root TabView (mode-dependent) + session-expiry banner
│   ├── ProfileView.swift          # Sign-in / account / Customer|Owner mode picker / delete account
│   ├── NameSetupView.swift        # First-run sheet to set a display name
│   ├── BusinessSignupView.swift   # Apply for the business (Owner) role
│   ├── MoreView.swift             # Settings, About, Help & Support, Privacy, Terms
│   ├── SettingsView.swift         # Appearance settings
│   ├── AboutView.swift            # App info
│   ├── MailComposeView.swift      # MFMailComposeViewController wrapper
│   ├── SafariView.swift           # SFSafariViewController wrapper
│   ├── ExploreView.swift          # Cafe browsing + Explore navigation stack
│   ├── CafeDetailView.swift       # Cafe detail: photos, reviews, loyalty card, report
│   ├── PhotoCarouselView.swift    # Swipeable cafe photo gallery
│   ├── LoyaltyCardView.swift      # Wallet-style loyalty card, slide-to-redeem, past rewards
│   ├── ReviewsView.swift          # Review list for a cafe
│   ├── WriteReviewView.swift      # Star picker + comment + submit
│   ├── ReportContentView.swift    # Report a review or photo
│   ├── ConfettiView.swift         # CAEmitterLayer confetti burst
│   ├── ScanView.swift             # QR scan + check-in (Customer mode)
│   ├── QRCodeView.swift           # QR code display: dynamic + static (Business mode)
│   ├── CafeManagementView.swift   # Owned cafe list (Business mode)
│   ├── CreateCafeView.swift       # Register a new cafe (name, contact, location)
│   ├── CafeOwnerDetailView.swift  # Loyalty programs + stats + archive/restore for a cafe
│   ├── PhotoEditSlotsView.swift   # Owner photo upload/replace/delete grid
│   └── CardView.swift             # Reusable card component
├── ViewModels/
│   ├── AuthenticationViewModel.swift # Auth state, active mode, refresh, account deletion
│   ├── ExploreViewModel.swift        # Cafe list state
│   ├── ProfileViewModel.swift        # Profile / name update
│   ├── QRCodeViewModel.swift         # Dynamic + static QR token fetch / generate / regenerate / disable
│   ├── LoyaltyCardViewModel.swift    # Loyalty card loading + redeem
│   ├── ReviewViewModel.swift         # Review summary, list, submit
│   ├── ReportViewModel.swift         # Submit content reports
│   ├── CafeManagementViewModel.swift # Owned cafe list
│   ├── CafeOwnerViewModel.swift      # Program list, archive/restore, per-program stats
│   ├── CafePhotoViewModel.swift      # Photo list / upload / replace / delete
│   └── CreateCafeViewModel.swift     # Cafe creation form + CoreLocation
└── Models/
    ├── User.swift            # id, email, name, roles ([Role]); Role is BUSINESS only. UserMode (customer/business)
    ├── Cafe.swift            # id, name, address, country, contact, location, hasActiveLoyaltyProgram, staticQrEnabled
    ├── LoyaltyProgram.swift  # id, vendorId, goalCount, active, createdAt
    ├── LoyaltyCard.swift     # card + programStartedAt
    ├── ProgramStats.swift    # activeCount / redeemableCount / redeemedCount
    ├── Review.swift          # Review + ReviewSummary
    ├── CafePhoto.swift       # photo metadata
    └── ContentReport.swift   # report reasons + request
```

## Architecture

MVVM with Swift's `@Observable` framework. Views inject view models and shared stores via `@Environment`. All async work uses Swift concurrency (`async/await`).

**HTTP layer** — every request goes through `APIClient.shared`, which injects the Bearer token and converts non-2xx responses into typed `APIError` (surfacing the server's `message` field). On a `401` it clears the token. `JSONDecoder.api` handles snake_case keys and ISO 8601 dates; models with their own `CodingKeys` (`User`, `Cafe`) use a plain decoder.

**Navigation** — `AppNavigationState` is `@Observable` and injected at the root. It owns the active tab (`selectedTab`), the Explore stack (`explorePath: [ExploreDestination]`), and the cafe-management stack (`cafeManagementPath: [CafeManagementDestination]`). This enables cross-tab navigation — e.g. a successful check-in switches to Explore and pushes the cafe's detail view.

**ViewModel stability** — `CafeVMStore` (owned by `ExploreView`) keeps one `LoyaltyCardViewModel` and one `ReviewViewModel` per cafe UUID, so navigating back to a previously-visited cafe reuses the existing VM instead of re-fetching.

## Tabs & Modes

`AppView` renders a `TabView` whose tabs depend on the **active mode** (`UserMode`, stored in `UserDefaults`):

| Active mode | Tabs |
|-------------|------|
| Customer | Explore · Check-in (scan) · Profile · More |
| Business | My Cafes · Check-in (QR code) · Profile · More |

Everyone is implicitly a customer. `BUSINESS` is an elevated role granted out of band (manual approval). The Profile tab shows a `Customer | Owner` picker that flips the active mode locally (no API call). Tapping **Owner** without the role opens `BusinessSignupView` to apply; once granted, the app picks it up on the next user refresh. `AuthenticationViewModel` holds both `currentUser` (roles from the backend) and `activeMode`.

## Authentication

Sign-in lives in the **Profile tab** via Google or Apple. On first login the backend creates the account (`isNewUser: true`). The JWT is stored in `AuthTokenStore` and attached to all authenticated requests. A first-run user with no display name is shown `NameSetupView` (which calls `PATCH /users/{id}`).

`AppView` watches the token's expiry: it shows a "session expires soon" banner with a one-tap renew within 5 minutes of expiry, and resets to the sign-in screen if the token has already expired or is cleared by a `401`. When the app returns to the foreground it refreshes the current user (`GET /users/{id}`).

**Account deletion** — Profile → Delete Account calls `deleteAccount`, which (for Apple users) re-authenticates to obtain a revocation code, calls `DELETE /users/{id}` (with `?appleCode=` when present), disconnects the Google session, and signs out locally.

## QR Check-In (Customer mode)

The **Check-in tab** opens the camera via VisionKit's `DataScannerViewController`. When a QR code is detected, scanning pauses and a sheet shows the cafe name and a **Check In!** button. Tapping it:

1. Verifies the JWT signature (RS256) against the backend's public key, embedded in the app in PKCS#1 form.
2. POSTs the token to `POST /check-in`.
3. On success: fetches the cafe (`GET /vendors/{id}`), switches to Explore, and pushes `CafeDetailView` with a confetti animation.

Client errors (malformed token → "The QR code does not contain a valid token."; bad signature → "QR code signature is invalid.") and server errors (the `{ "message": ... }` body, verbatim) are shown in the sheet.

## QR Code Display (Business mode)

The **Check-in tab** in Business mode shows the cafe's QR code. It fetches the owner's cafes (`GET /vendors/mine`), lets them pick one, and displays either:

- a **dynamic** code from `GET /vendors/{id}/qr-token` (valid 10 minutes; auto-refreshed before expiry, plus a manual Refresh), or
- a **static** code (`GET`/`POST /vendors/{id}/static-qr-token`) that never expires — suitable for printing. The owner can generate it, **regenerate** it (`.../regenerate`, invalidating the old printed code), or disable it (`DELETE`).

## Cafe Management (Business mode)

The **My Cafes tab** lists cafes owned by the user (`GET /vendors/mine`). A `+` button (and the empty-state CTA) opens `CreateCafeView` — name (required), Instagram URL, email, phone, address, country, and optional GPS via `CLLocationManager` — which calls `POST /vendors`.

Tapping a cafe pushes `CafeOwnerDetailView`, showing all loyalty programs (`GET /loyalty/programs/{vendorId}/all`), newest first. Each program row shows its goal count, creation date, Active/Archived badge, per-program card counts (`GET /loyalty/programs/{programId}/stats`), and an Archive/Restore button (`PATCH /loyalty/programs/{programId}`). A `+` creates a new program (`POST /loyalty/programs`). Owners manage cafe photos via `PhotoEditSlotsView` (upload/replace/delete).

## Loyalty Cards (Customer mode)

`CafeDetailView` shows a **My Loyalty Card** button (with a badge dot when a reward is redeemable). It pushes `LoyaltyCardView`, which loads the customer's cards for that cafe (`GET /loyalty/cards/mine?vendorId=`) and renders Wallet-style tiles:

- **Active** — stamp grid of filled/outlined cup icons; footer shows "Since [Month Year] · N stamps to go" using `programStartedAt`.
- **Redeemable** — full grid with a slide-to-redeem bar; dragging past ~90% calls `POST /loyalty/cards/{cardId}/redeem` (spinner until the server confirms, then the card moves to Past Rewards).
- **Past Rewards** — redeemed cards, dimmed, "Since [Month Year] · Redeemed ✓".

`LoyaltyCard.programStartedAt` decodes from the ISO 8601 response field (formatter with `.withFractionalSeconds`).

## Reviews

`CafeDetailView` shows a summary row (`★ 4.9 | 39 reviews`, or `★ - | 0 reviews`) below the cafe title; tapping it opens `ReviewsView`. A **Write a Review** action opens `WriteReviewView` (star rating 1–5 required, optional comment). Any authenticated user may submit multiple reviews per cafe; the list and summary refresh after submission.

## Photos & Reporting

Cafe photos appear in a `PhotoCarouselView` on `CafeDetailView`, loaded from `GET /vendors/{vendorId}/photos` and fetched via each photo's `/content` URL. Customers can report a review or photo through `ReportContentView` (`POST /reports`); a single report hides the content immediately, in line with App Store Guideline 1.2.

## Color palette

Defined in `Color+Claude.swift` — use only these tokens: `claudeInk` (primary text / interactive fills), `claudeSubtle` (secondary text, muted icons, stars), `claudeSand` (input/track fills), `claudeBackground` (page/card backgrounds), `claudeCrail` (terracotta accent).
