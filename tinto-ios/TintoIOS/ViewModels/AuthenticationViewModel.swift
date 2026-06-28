//
//  AuthenticationViewModel.swift
//  TintoIOS
//
//  Created by Wei Wang on 07.12.25.
//

import SwiftUI
import Observation
import AuthenticationServices

@Observable
class AuthenticationViewModel {
    var currentUser: User?
    var isLoading = false
    var errorMessage: String?
    var isNewUser = false
    var activeMode: UserMode?

    var isAuthenticated: Bool {
        currentUser != nil
    }

    var needsNameSetup: Bool {
        isAuthenticated && currentUser?.name == nil
    }

    private let authService: AuthenticationServiceProtocol
    private let userDefaultsKey = "currentUser"
    private let activeModeKey = "activeMode"
    private let loginProviderKey = "loginProvider"

    var loginProvider: String? {
        UserDefaults.standard.string(forKey: loginProviderKey)
    }

    init(authService: AuthenticationServiceProtocol = AuthenticationService()) {
        self.authService = authService
        loadSavedUser()
        loadActiveMode()
    }

    // MARK: - Sign In / Sign Up

    @MainActor
    func signInWithGoogle() async {
        isLoading = true
        errorMessage = nil

        do {
            let result = try await authService.signInWithGoogle()
            currentUser = result.user
            isNewUser = result.isNewUser
            saveUser(result.user)
            UserDefaults.standard.set("google", forKey: loginProviderKey)
            if activeMode == nil || (activeMode == .business && !result.user.isBusiness) {
                activeMode = .customer
                saveActiveMode()
            }
        } catch {
            errorMessage = error.userFacingMessage
            print("Google Sign In failed: \(error)")
        }

        isLoading = false
    }

    @MainActor
    func signInWithApple() async {
        isLoading = true
        errorMessage = nil

        do {
            let result = try await authService.signInWithApple()
            currentUser = result.user
            isNewUser = result.isNewUser
            saveUser(result.user)
            UserDefaults.standard.set("apple", forKey: loginProviderKey)
            if activeMode == nil || (activeMode == .business && !result.user.isBusiness) {
                activeMode = .customer
                saveActiveMode()
            }
        } catch {
            if let authError = error as? AuthenticationError, case .cancelled = authError {
                // Ignore cancellation
            } else if let appleError = error as? ASAuthorizationError, appleError.code == .canceled {
                // Ignore cancellation
            } else {
                errorMessage = error.userFacingMessage
            }
            print("Apple Sign In failed: \(error)")
        }

        isLoading = false
    }

    @MainActor
    func signUpWithEmail(email: String, password: String, name: String?) async {
        await emailAuth { try await self.authService.register(email: email, password: password, name: name) }
    }

    @MainActor
    func signInWithEmail(email: String, password: String) async {
        await emailAuth { try await self.authService.loginWithEmail(email: email, password: password) }
    }

    @MainActor
    private func emailAuth(_ action: () async throws -> AuthenticationService.SignInResult) async {
        isLoading = true
        errorMessage = nil

        do {
            let result = try await action()
            currentUser = result.user
            isNewUser = result.isNewUser
            saveUser(result.user)
            UserDefaults.standard.set("email", forKey: loginProviderKey)
            if activeMode == nil || (activeMode == .business && !result.user.isBusiness) {
                activeMode = .customer
                saveActiveMode()
            }
        } catch {
            errorMessage = error.userFacingMessage
            print("Email auth failed: \(error)")
        }

        isLoading = false
    }

    @MainActor
    func signInWithAppleToken(idToken: String) async throws {
        let result = try await authService.signInWithAppleToken(idToken: idToken)
        currentUser = result.user
        isNewUser = result.isNewUser
        saveUser(result.user)
        UserDefaults.standard.set("apple", forKey: loginProviderKey)
        if activeMode == nil || (activeMode == .business && !result.user.isBusiness) {
            activeMode = .customer
            saveActiveMode()
        }
    }

    // MARK: - Sign Out

    @MainActor
    func signOut() {
        authService.signOut()
        currentUser = nil
        activeMode = nil
        clearSavedUser()
        UserDefaults.standard.removeObject(forKey: activeModeKey)
        UserDefaults.standard.removeObject(forKey: loginProviderKey)
    }

    // MARK: - Account Deletion

    @MainActor
    func deleteAccount() async throws {
        guard let user = currentUser else { return }
        isLoading = true
        errorMessage = nil

        do {
            var appleCode: String? = nil
            if loginProvider == "apple" {
                // Prompt user to re-authenticate with Apple to get revocation authorizationCode
                let (_, code) = try await authService.performAppleSignInForRevocation()
                appleCode = code
            }

            // Call backend to delete user account
            try await authService.deleteAccount(userId: user.id, appleCode: appleCode)

            // Success, now clean up client-side provider sessions
            if loginProvider == "google" {
                try? await authService.disconnectGoogle()
            }

            // Finally, sign out locally
            signOut()
        } catch {
            errorMessage = error.localizedDescription
            isLoading = false
            throw error
        }

        isLoading = false
    }

    // MARK: - Session Expiry

    @MainActor
    func handleSessionExpiry() {
        signOut()
        errorMessage = "Your session has expired. Please sign in again."
    }

    // MARK: - User Updates

    @MainActor
    func refreshCurrentUser() async {
        guard let user = currentUser,
              let url = URL(string: "\(Config.baseURL)/users/\(user.id)") else { return }
        do {
            let data = try await APIClient.shared.get(url)
            updateUser(try JSONDecoder().decode(User.self, from: data))
        } catch {}
    }

    func updateUser(_ user: User) {
        currentUser = user
        saveUser(user)
        if activeMode == .business && !user.isBusiness {
            activeMode = .customer
            saveActiveMode()
        }
    }

    func setActiveMode(_ mode: UserMode) {
        activeMode = mode
        saveActiveMode()
    }

    // MARK: - Persistence

    private func saveUser(_ user: User) {
        if let encoded = try? JSONEncoder().encode(user) {
            UserDefaults.standard.set(encoded, forKey: userDefaultsKey)
        }
    }

    private func loadSavedUser() {
        if let data = UserDefaults.standard.data(forKey: userDefaultsKey),
           let user = try? JSONDecoder().decode(User.self, from: data) {
            currentUser = user
        }
    }

    private func clearSavedUser() {
        UserDefaults.standard.removeObject(forKey: userDefaultsKey)
    }

    private func saveActiveMode() {
        UserDefaults.standard.set(activeMode?.rawValue, forKey: activeModeKey)
    }

    private func loadActiveMode() {
        if let raw = UserDefaults.standard.string(forKey: activeModeKey),
           let mode = UserMode(rawValue: raw) {
            activeMode = mode
        } else {
            activeMode = .customer
        }
    }
}
