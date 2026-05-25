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

    var isAuthenticated: Bool {
        currentUser != nil
    }

    private let authService = AuthenticationService()
    private let userDefaultsKey = "currentUser"

    init() {
        loadSavedUser()
    }

    // MARK: - Sign In / Sign Up

    @MainActor
    func signInWithGoogle(as userType: User.UserType) async {
        isLoading = true
        errorMessage = nil

        do {
            let result = try await authService.signInWithGoogle(as: userType)
            currentUser = result.user
            isNewUser = result.isNewUser
            saveUser(result.user)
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
        clearSavedUser()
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
}
