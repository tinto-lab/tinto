//
//  ProfileView.swift
//  TintoIOS
//
//  Created by Wei Wang on 07.12.25.
//

import SwiftUI
import GoogleSignIn
import GoogleSignInSwift

struct ProfileView: View {
    @Environment(AuthenticationViewModel.self) private var authViewModel
    
    var body: some View {
        NavigationStack {
            if authViewModel.isAuthenticated {
                // Authenticated Profile View
                authenticatedProfileView
            } else {
                // Login View
                loginProfileView
            }
        }
    }
    
    // MARK: - Authenticated View
    
    private var authenticatedProfileView: some View {
        List {
            if let user = authViewModel.currentUser {
                Section("User Info") {
                    LabeledContent("Name", value: user.name)
                    LabeledContent("Email", value: user.email)
                    LabeledContent("Type", value: user.userType.rawValue)
                }
            }
            
            Section {
                Button("Sign Out", role: .destructive) {
                    authViewModel.signOut()
                }
            }
        }
        .navigationTitle("Profile")
    }
    
    // MARK: - Login View
    
    private var loginProfileView: some View {
        VStack(spacing: 30) {
            Spacer()
            
            // App Logo/Title
            VStack(spacing: 10) {
                Image(systemName: "cup.and.saucer.fill")
                    .font(.system(size: 80))
                    .foregroundStyle(.blue)
                
                Text("Welcome to Tinto")
                    .font(.system(size: 32, weight: .bold))
                
                Text("Sign in with Google to save your favorite cafes and access personalized features")
                    .font(.body)
                    .foregroundStyle(.secondary)
                    .multilineTextAlignment(.center)
                    .padding(.horizontal, 40)
            }
            
            Spacer()
            
            // Google Sign In Button
            if isGoogleSignInConfigured {
                GoogleSignInButton(action: handleGoogleSignIn)
                    .frame(height: 50)
                    .cornerRadius(8)
                    .padding(.horizontal, 40)
            } else {
                VStack(spacing: 8) {
                    Text("Google Sign In not configured")
                        .foregroundStyle(.secondary)
                        .font(.subheadline)
                    Text("See GOOGLE_SIGNIN_SETUP.md for instructions")
                        .foregroundStyle(.tertiary)
                        .font(.caption)
                }
                .padding(.horizontal, 40)
            }
            
            // Error Message
            if let errorMessage = authViewModel.errorMessage {
                Text(errorMessage)
                    .font(.caption)
                    .foregroundStyle(.red)
                    .padding()
                    .background(Color(.systemGray6))
                    .cornerRadius(8)
                    .padding(.horizontal, 40)
            }
            
            // Continue without signing in
            Button {
                // User can just navigate to other tabs
            } label: {
                Text("Browse without signing in")
                    .font(.subheadline)
                    .foregroundStyle(.secondary)
            }
            .padding(.bottom, 40)
            
            Spacer()
        }
        .navigationTitle("Profile")
        .overlay {
            if authViewModel.isLoading {
                Color.black.opacity(0.3)
                    .ignoresSafeArea()
                
                ProgressView()
                    .scaleEffect(1.5)
                    .tint(.blue)
            }
        }
    }
    
    // MARK: - Helpers
    
    private var isGoogleSignInConfigured: Bool {
        GIDSignIn.sharedInstance.configuration != nil
    }
    
    private func handleGoogleSignIn() {
        Task {
            await authViewModel.signInWithGoogle()
        }
    }
}

// MARK: - Previews

#Preview("Not Authenticated") {
    ProfileView()
        .environment(AuthenticationViewModel())
}

#Preview("Authenticated - Customer") {
    let viewModel = AuthenticationViewModel()
    viewModel.currentUser = User(
        id: UUID(),
        name: "John Doe",
        email: "john.doe@example.com",
        userType: .customer
    )
    return ProfileView()
        .environment(viewModel)
}

#Preview("Authenticated - Business") {
    let viewModel = AuthenticationViewModel()
    viewModel.currentUser = User(
        id: UUID(),
        name: "Coffee Shop Owner",
        email: "owner@coffeeshop.com",
        userType: .business
    )
    return ProfileView()
        .environment(viewModel)
}

#Preview("Loading State") {
    let viewModel = AuthenticationViewModel()
    viewModel.isLoading = true
    return ProfileView()
        .environment(viewModel)
}

#Preview("Error State") {
    let viewModel = AuthenticationViewModel()
    viewModel.errorMessage = "Failed to sign in. Please check your internet connection and try again."
    return ProfileView()
        .environment(viewModel)
}
