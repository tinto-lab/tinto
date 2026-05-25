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

## Architecture

MVVM with Swift's `@Observable` framework. Views inject view models via `@Environment`. All async work uses Swift concurrency (`async/await`).

## Authentication

Sign-in and sign-up are both handled in the **Profile tab** via Google Sign-In. On first login the backend creates the account (`isNewUser: true`); subsequent logins return the existing account. The JWT is stored in `AuthTokenStore` and attached to all authenticated requests.
