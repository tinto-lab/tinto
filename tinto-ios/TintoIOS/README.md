# ☕ Tinto iOS

A beautiful iOS app for discovering and exploring amazing coffee shops.

## 📱 Features

### Current Features
- **Browse Coffee Shops** - Explore cafes without needing to sign in
- **Google Sign-In** - Optional authentication for personalized features
- **User Profiles** - Manage your account and preferences
- **Tab-Based Navigation** - Easy access to Explore, Scan, and Profile sections
- **Modern SwiftUI Design** - Built with the latest SwiftUI best practices

### Coming Soon
- Map integration for finding nearby cafes
- Save favorite coffee shops
- Reviews and ratings
- NFC tag scanning for cafe check-ins
- Business owner features

## 🛠️ Tech Stack

- **Language:** Swift
- **UI Framework:** SwiftUI
- **Architecture:** MVVM with Observation framework
- **Authentication:** Google Sign-In SDK
- **Minimum iOS Version:** iOS 17.0+
- **Dependency Management:** Swift Package Manager

## 🚀 Getting Started

### Prerequisites

- Xcode 15.0 or later
- iOS 17.0+ device or simulator
- macOS 14.0+ (Sonoma)
- [Google Cloud Console](https://console.cloud.google.com/) account (for Google Sign-In)

### Installation

1. **Clone the repository**
   ```bash
   git clone https://github.com/yourusername/tinto-ios.git
   cd tinto-ios
   ```

2. **Open the project**
   ```bash
   open TintoIOS.xcodeproj
   ```

3. **Install dependencies**
   - Xcode will automatically resolve Swift Package Manager dependencies
   - If not, go to `File > Packages > Resolve Package Versions`

4. **Configure Google Sign-In** (Optional but recommended)
   
   See [GOOGLE_SIGNIN_SETUP.md](GOOGLE_SIGNIN_SETUP.md) for detailed instructions.
   
   Quick steps:
   - Create a Google Cloud project
   - Enable Google Sign-In API
   - Download `GoogleService-Info.plist`
   - Add to project (DO NOT commit this file!)
   - Configure URL scheme in Xcode

5. **Build and Run**
   - Select your target device or simulator
   - Press `Cmd + R` or click the Play button

## 📂 Project Structure

```
TintoIOS/
├── App/
│   ├── TintoIOSApp.swift          # App entry point
│   └── AppView.swift              # Main tab view
├── Views/
│   ├── ProfileView.swift          # Profile & login view
│   ├── ExploreView.swift          # Cafe browsing
│   ├── CafeDetailView.swift       # Individual cafe details
│   ├── LoginView.swift            # (Deprecated - moved to ProfileView)
│   └── WriteTagView.swift         # NFC tag writing
├── ViewModels/
│   ├── AuthenticationViewModel.swift  # Authentication state
│   ├── ProfileViewModel.swift         # Profile management
│   └── ScanViewModel.swift           # NFC scanning logic
├── Services/
│   └── AuthenticationService.swift    # Google Sign-In service
├── Models/
│   ├── User.swift                 # User data model
│   └── Cafe.swift                 # Cafe data model
└── Documentation/
    ├── GOOGLE_SIGNIN_SETUP.md
    ├── AUTHENTICATION_SETUP.md
    ├── LOGIN_IN_PROFILE_TAB.md
    └── EMAIL_PASSWORD_AUTH_GUIDE.md
```

## 🏗️ Architecture

This app uses **MVVM (Model-View-ViewModel)** architecture with Swift's modern **Observation** framework:

- **Models:** Data structures (`User`, `Cafe`)
- **Views:** SwiftUI views (`ProfileView`, `ExploreView`)
- **ViewModels:** Observable business logic (`@Observable` classes)
- **Services:** API and third-party integrations

### Key Architectural Decisions

- ✅ **Observation Framework** - Using `@Observable` instead of `ObservableObject`
- ✅ **Environment Objects** - Dependency injection via `@Environment`
- ✅ **Async/Await** - Modern Swift concurrency throughout
- ✅ **No Login Wall** - Users can browse without signing in
- ✅ **Optional Authentication** - Sign-in available in Profile tab

## 🔐 Authentication

The app uses **Google Sign-In** for authentication:

- **Optional login** - Users can browse the app without signing in
- **Profile tab** - Login UI is located in the Profile tab
- **Persistent sessions** - Users stay signed in between app launches
- **Secure storage** - User data stored in `UserDefaults` (consider Keychain for production)

### User Types

- **Customer** - Browse cafes, save favorites, write reviews
- **Business** - Manage cafe listings (coming soon)

## 🧪 Testing

### SwiftUI Previews

The app includes comprehensive SwiftUI previews for rapid development:

```swift
#Preview("Not Authenticated") {
    ProfileView()
        .environment(AuthenticationViewModel())
}

#Preview("Authenticated - Customer") {
    let viewModel = AuthenticationViewModel()
    viewModel.currentUser = User(...)
    return ProfileView()
        .environment(viewModel)
}
```

### Running Tests

```bash
# Run all tests
Cmd + U

# Or via command line
xcodebuild test -scheme TintoIOS -destination 'platform=iOS Simulator,name=iPhone 15'
```

## 🎨 Design

- **Design Language:** Apple Human Interface Guidelines
- **Color Scheme:** Blue and purple gradients
- **Typography:** SF Pro (System font)
- **Icons:** SF Symbols

## 🤝 Contributing

Contributions are welcome! Please follow these steps:

1. Fork the repository
2. Create a feature branch (`git checkout -b feature/amazing-feature`)
3. Commit your changes (`git commit -m 'Add amazing feature'`)
4. Push to the branch (`git push origin feature/amazing-feature`)
5. Open a Pull Request

### Code Style

- Follow Swift API Design Guidelines
- Use SwiftUI best practices
- Add SwiftUI previews for all views
- Comment complex business logic
- Use meaningful variable and function names

## 📝 License

This project is licensed under the MIT License - see the [LICENSE](LICENSE) file for details.

## 👥 Authors

- **Wei Wang** - *Initial work* - [GitHub Profile](https://github.com/yourusername)

## 🙏 Acknowledgments

- [Google Sign-In SDK](https://developers.google.com/identity/sign-in/ios)
- [Swift Package Manager](https://swift.org/package-manager/)
- Coffee shop icons and images from SF Symbols

## 📧 Contact

Have questions or suggestions? Feel free to:
- Open an issue
- Submit a pull request
- Contact: your.email@example.com

## 🗺️ Roadmap

### Version 1.1 (Next Release)
- [ ] MapKit integration for cafe locations
- [ ] Save favorite cafes
- [ ] Basic reviews and ratings
- [ ] User profile customization

### Version 1.2
- [ ] NFC tag scanning implementation
- [ ] Business owner dashboard
- [ ] Cafe search and filters
- [ ] Social sharing features

### Version 2.0
- [ ] Apple Sign-In integration
- [ ] Email/Password authentication
- [ ] Backend API integration
- [ ] Push notifications
- [ ] Offline mode

---

**Made with ☕ and ❤️**
