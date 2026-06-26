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
    var activeRole: User.UserType?

    var isAuthenticated: Bool {
        currentUser != nil
    }

    var needsNameSetup: Bool {
        isAuthenticated && currentUser?.name == nil
    }

    private let authService: AuthenticationServiceProtocol
    private let userDefaultsKey = "currentUser"
    private let activeRoleKey = "activeRole"
    private let loginProviderKey = "loginProvider"

    var loginProvider: String? {
        UserDefaults.standard.string(forKey: loginProviderKey)
    }

    init(authService: AuthenticationServiceProtocol = AuthenticationService()) {
        self.authService = authService
        loadSavedUser()
        loadActiveRole()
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
            if activeRole == nil || !result.user.userTypes.contains(activeRole!) {
                activeRole = result.user.userTypes.first
                saveActiveRole()
            }
        } catch {
            errorMessage = error.localizedDescription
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
            if activeRole == nil || !result.user.userTypes.contains(activeRole!) {
                activeRole = result.user.userTypes.first
                saveActiveRole()
            }
        } catch {
            if let authError = error as? AuthenticationError, case .cancelled = authError {
                // Ignore cancellation
            } else if let appleError = error as? ASAuthorizationError, appleError.code == .canceled {
                // Ignore cancellation
            } else {
                errorMessage = error.localizedDescription
            }
            print("Apple Sign In failed: \(error)")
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
        if activeRole == nil || !result.user.userTypes.contains(activeRole!) {
            activeRole = result.user.userTypes.first
            saveActiveRole()
        }
    }

    // MARK: - Sign Out

    @MainActor
    func signOut() {
        authService.signOut()
        currentUser = nil
        activeRole = nil
        clearSavedUser()
        UserDefaults.standard.removeObject(forKey: activeRoleKey)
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
        if let active = activeRole, !user.userTypes.contains(active) {
            activeRole = user.userTypes.first
            saveActiveRole()
        }
    }

    func setActiveRole(_ role: User.UserType) {
        activeRole = role
        saveActiveRole()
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

    private func saveActiveRole() {
        UserDefaults.standard.set(activeRole?.rawValue, forKey: activeRoleKey)
    }

    private func loadActiveRole() {
        if let raw = UserDefaults.standard.string(forKey: activeRoleKey),
           let role = User.UserType(rawValue: raw) {
            activeRole = role
        } else {
            activeRole = currentUser?.userTypes.first
        }
    }
}
