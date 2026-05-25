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
    @Environment(\.colorScheme) private var colorScheme
    @State private var selectedType: User.UserType = .customer

    var body: some View {
        NavigationStack {
            if authViewModel.isAuthenticated {
                authenticatedView
            } else {
                unauthenticatedView
            }
        }
    }

    // MARK: - Authenticated

    private var authenticatedView: some View {
        List {
            if let user = authViewModel.currentUser {
                Section("Account") {
                    LabeledContent("Name", value: user.name)
                    LabeledContent("Email", value: user.email)
                    LabeledContent("Type", value: user.userType.displayName)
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

    // MARK: - Unauthenticated

    private var unauthenticatedView: some View {
        VStack(spacing: 0) {
            Spacer()

            VStack(spacing: 12) {
                Image(systemName: "cup.and.saucer.fill")
                    .font(.system(size: 72))
                    .foregroundStyle(.brown)

                Text("Tinto")
                    .font(.system(size: 40, weight: .bold))
            }

            Spacer()

            VStack(spacing: 20) {
                Picker("Sign in as", selection: $selectedType) {
                    Text("Customer").tag(User.UserType.customer)
                    Text("Business Owner").tag(User.UserType.business)
                }
                .pickerStyle(.segmented)
                .padding(.horizontal, 40)

                if isGoogleSignInConfigured {
                    GoogleSignInButton(
                        scheme: colorScheme == .dark ? .dark : .light,
                        action: handleGoogleSignIn
                    )
                    .frame(height: 50)
                    .clipShape(RoundedRectangle(cornerRadius: 8))
                    .padding(.horizontal, 40)
                } else {
                    Text("Google Sign In not configured")
                        .foregroundStyle(.secondary)
                        .font(.subheadline)
                }

                if let errorMessage = authViewModel.errorMessage {
                    Text(errorMessage)
                        .font(.caption)
                        .foregroundStyle(.red)
                        .padding(.horizontal, 16)
                        .padding(.vertical, 10)
                        .background(Color(.systemGray6))
                        .clipShape(RoundedRectangle(cornerRadius: 8))
                        .padding(.horizontal, 40)
                }

                Text("Don't have an account? Sign up with Google above.")
                    .font(.subheadline)
                    .foregroundStyle(.secondary)
                    .multilineTextAlignment(.center)
                    .padding(.horizontal, 40)
            }
            .padding(.bottom, 48)
        }
        .navigationTitle("Sign In")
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
            await authViewModel.signInWithGoogle(as: selectedType)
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
