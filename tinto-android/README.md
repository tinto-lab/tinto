# tinto-android

Android port of the Tinto iOS app. Kotlin, Jetpack Compose, Material 3, MVVM with `ViewModel` + `StateFlow` — the direct analog of the iOS SwiftUI/`@Observable` architecture. Full feature parity: customer mode (explore, QR check-in, loyalty cards, reviews, reporting) and business mode (cafe management, loyalty programs, dynamic/static QR codes, photo management).

## Getting started

1. Open `tinto-android/` in Android Studio (Ladybug or newer). It supplies the Gradle wrapper and Android SDK on first sync. (Alternatively, run `gradle wrapper` once if you have a standalone Gradle install.)
2. Debug builds point at `http://10.0.2.2:8080` — the host machine's localhost from the emulator — so start the backend with `./gradlew quarkusDev` in `tinto-backend`. Release builds use the Cloud Run URL. Both are set via `BuildConfig.BASE_URL` in `app/build.gradle.kts`.
3. Run the `app` configuration on an emulator or device.

## Google Sign-In setup

Google Sign-In uses Credential Manager and is disabled until configured (the button shows "not configured", mirroring iOS). To enable it:

1. In the Google Cloud project the backend accepts tokens from, create an **Android** OAuth client (package `com.tinto.android` + your SHA-1) *and* note the existing **Web** client ID.
2. Put the **web** client ID in `app/build.gradle.kts` → `GOOGLE_WEB_CLIENT_ID`. Credential Manager needs the web client ID as `serverClientId`; the Android client just has to exist in the same project.

Apple Sign-In is intentionally not offered on Android (no first-class SDK); Apple-account users can register with email/password or Google. Email/password uses the backend's `/auth/register` and `/auth/login/email`.

## Structure

```
app/src/main/java/com/tinto/android/
├── Config.kt              # BASE_URL / Google client ID (from BuildConfig)
├── TintoApp.kt            # Application: initializes Prefs + AuthTokenStore
├── MainActivity.kt        # Single activity, Compose content
├── core/                  # ApiClient (OkHttp), AuthTokenStore, Prefs, Json config
├── model/Models.kt        # Cafe, LoyaltyCard/Program, Review, User, … (kotlinx.serialization)
├── auth/                  # AuthenticationService (Credential Manager + email/password)
├── checkin/CheckIn.kt     # QR JWT RS256 verification + POST /check-in
├── viewmodel/             # 1:1 ports of the iOS ViewModels (StateFlow)
└── ui/
    ├── AppView.kt         # Mode-dependent bottom tabs + session-expiry banner
    ├── navigation/        # Routes (Cafe passed as JSON arg) + NavHost
    ├── theme/             # Claude color tokens (light/dark) + theme preference
    ├── components/        # CardView, InfoRow, PhotoCarousel, Confetti, titles
    └── screens/           # One file per iOS view
```

## Conventions (mirroring `tinto-ios`)

- **Networking**: everything goes through `core/ApiClient`; never use OkHttp directly in a ViewModel. It injects the Bearer token, surfaces the server `message` as `ApiError`, and clears the token on 401.
- **Colors**: only the five `Claude` tokens (`ink`, `subtle`, `sand`, `background`, `crail`) from `ui/theme/Color.kt`. Do not add new tokens.
- **VM reuse**: `activityViewModel(key = "…-$cafeId")` ports the iOS `CafeVMStore` — back-navigation to a cafe reuses its loyalty/review VMs instead of re-fetching.
- **Auth state in UI**: observe `AuthTokenStore.tokenFlow`; don't read the token imperatively inside composables.

## Platform differences vs iOS

- The embedded MapKit map is replaced by an "Open in Maps" row (`geo:` intent) — an embedded Google Map would require an API key.
- Sign in with Apple is omitted (see above).
- Session renewal from the expiry banner sends the user to the sign-in screen rather than silently re-authenticating.
- Mail composer flows (support, business signup) use `mailto:` intents.
