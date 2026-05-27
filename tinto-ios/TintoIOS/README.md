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
├── AppNavigationState.swift           # Shared nav state: selectedTab + explorePath
├── AuthenticationService.swift        # Google Sign-In + backend auth
├── AuthTokenStore.swift               # JWT storage
├── Config.swift                       # Base URL config
├── Views/
│   ├── AppView.swift                  # Root tab view (programmatic tab selection)
│   ├── ProfileView.swift              # Sign-in / account / role switching
│   ├── ExploreView.swift              # Cafe browsing + navigation stack
│   ├── CafeDetailView.swift           # Cafe detail (optional celebration animation)
│   ├── ConfettiView.swift             # CAEmitterLayer confetti burst
│   ├── ScanView.swift                 # QR scan + check-in (Customer only)
│   ├── QRCodeView.swift               # QR code display (Business only)
│   └── CardView.swift                 # Reusable card component
├── ViewModels/
│   ├── AuthenticationViewModel.swift  # Auth state + active role (@Observable)
│   ├── ExploreViewModel.swift         # Cafe list state
│   ├── ProfileViewModel.swift         # Role management (add role)
│   └── QRCodeViewModel.swift          # QR token fetching + vendor selection
└── Models/
    ├── User.swift
    ├── Cafe.swift
    └── Vendor.swift
```

## Architecture

MVVM with Swift's `@Observable` framework. Views inject view models via `@Environment`. All async work uses Swift concurrency (`async/await`).

`AppNavigationState` is an `@Observable` class injected into the environment at the root. It owns the active tab (`selectedTab: AppTab`) and the Explore stack (`explorePath: [ExploreDestination]`), enabling cross-tab navigation — for example, a successful check-in on the Scan tab switches to the Explore tab and pushes the cafe's detail view.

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

## QR Code Display (Business mode)

The **QR Code tab** is visible only when the active role is `BUSINESS`. It fetches the authenticated user's venues from `GET /vendors/mine`, lets them select one from a dropdown (if they own more than one), then fetches a signed JWT from `GET /vendors/{id}/qr-token` and renders it as a QR code.

Tokens are valid for 10 minutes. After each successful fetch, the app schedules a one-shot 9-minute timer to request a fresh token — keeping the displayed code valid without manual intervention. A manual **Refresh** button is also available.

## Role Switching

A user can hold multiple roles (`CUSTOMER`, `BUSINESS`). The Profile tab shows a segmented picker (`Customer | Owner`) that controls the **active role** — which mode the app runs in. Switching the active role is a local, instant state change stored in `UserDefaults`; no API call is made.

If the user taps a role they don't yet have, a confirmation sheet appears. On confirmation, the role is added to their account via `POST /users/{userId}/roles`, and the app switches to that role. Roles are never removed through this interface.

`AuthenticationViewModel` holds both `currentUser` (all roles from the backend) and `activeRole` (the locally selected role).
