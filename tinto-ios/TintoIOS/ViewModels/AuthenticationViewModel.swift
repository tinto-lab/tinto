//
//  AuthenticationViewModel.swift
//  TintoIOS
//
//  Created by Wei Wang on 07.12.25.
//

import SwiftUI
import Observation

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

    private let authService: AuthenticationServiceProtocol
    private let userDefaultsKey = "currentUser"
    private let activeRoleKey = "activeRole"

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

    // MARK: - Sign Out

    @MainActor
    func signOut() {
        authService.signOut()
        currentUser = nil
        activeRole = nil
        clearSavedUser()
        UserDefaults.standard.removeObject(forKey: activeRoleKey)
    }

    // MARK: - Session Expiry

    @MainActor
    func handleSessionExpiry() {
        signOut()
        errorMessage = "Your session has expired. Please sign in again."
    }

    // MARK: - User Updates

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
