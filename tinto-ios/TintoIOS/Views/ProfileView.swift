//
//  ProfileView.swift
//  TintoIOS
//
//  Created by Wei Wang on 07.12.25.
//

import SwiftUI
import GoogleSignIn
import GoogleSignInSwift
import AuthenticationServices

struct ProfileView: View {
    @Environment(\.colorScheme) private var colorScheme
    @Environment(AuthenticationViewModel.self) private var authViewModel
    @State private var profileViewModel: ProfileViewModel
    @State private var roleToConfirm: User.UserType?
    @State private var showDeleteConfirmation = false
    @State private var showNameEdit = false
    @AppStorage("colorScheme") private var colorSchemePreference = "system"

    init(apiClient: APIClientProtocol = APIClient.shared) {
        self._profileViewModel = State(initialValue: ProfileViewModel(apiClient: apiClient))
    }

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
                Section("Mode") {
                    let types = user.userTypes
                    Picker("Mode", selection: Binding(
                        get: { authViewModel.activeRole ?? .customer },
                        set: { selected in
                            if types.contains(selected) {
                                authViewModel.setActiveRole(selected)
                            } else {
                                roleToConfirm = selected
                            }
                        }
                    )) {
                        Text("Customer").tag(User.UserType.customer)
                        Text("Owner").tag(User.UserType.business)
                    }
                    .pickerStyle(.segmented)

                    if profileViewModel.isLoading { ProgressView() }

                    if let roleError = profileViewModel.error {
                        Text(roleError)
                            .font(.caption)
                            .foregroundStyle(Color.secondary)
                    }
                }

                Section("Account") {
                    Button {
                        showNameEdit = true
                    } label: {
                        LabeledContent("Name", value: user.name ?? "")
                            .foregroundStyle(Color.claudeInk)
                    }
                    LabeledContent("Email", value: user.email)
                }

                Section("Appearance") {
                    Picker("Theme", selection: $colorSchemePreference) {
                        Text("System").tag("system")
                        Text("Light").tag("light")
                        Text("Dark").tag("dark")
                    }
                    .pickerStyle(.segmented)
                }
            }

            Section {
                Button("Sign Out", role: .destructive) {
                    authViewModel.signOut()
                }
                Button("Delete Account", role: .destructive) {
                    showDeleteConfirmation = true
                }
            }
        }
        .scrollContentBackground(.hidden)
        .background(Color.claudeBackground.ignoresSafeArea())
        .navigationTitle("Profile")
        .confirmationDialog(
            "Add \(roleToConfirm?.displayName ?? "") role?",
            isPresented: Binding(
                get: { roleToConfirm != nil },
                set: { if !$0 { roleToConfirm = nil } }
            ),
            titleVisibility: .visible
        ) {
            if let role = roleToConfirm {
                Button("Add \(role.displayName)") {
                    roleToConfirm = nil
                    Task { await profileViewModel.addRole(role, authViewModel: authViewModel) }
                }
            }
            Button("Cancel", role: .cancel) { roleToConfirm = nil }
        } message: {
            if let role = roleToConfirm {
                Text("You'll be able to use Tinto as a \(role.displayName).")
            }
        }
        .confirmationDialog(
            "Delete Account?",
            isPresented: $showDeleteConfirmation,
            titleVisibility: .visible
        ) {
            Button("Delete Permanently", role: .destructive) {
                Task {
                    do {
                        try await authViewModel.deleteAccount()
                    } catch {
                        // Error is stored and displayed in VM
                    }
                }
            }
            Button("Cancel", role: .cancel) {}
        } message: {
            Text("This action cannot be undone. All your data, including check-ins and reviews, will be permanently deleted.")
        }
        .sheet(isPresented: $showNameEdit) {
            NameEditSheet(profileViewModel: profileViewModel)
        }
    }

    // MARK: - Unauthenticated

    private var unauthenticatedView: some View {
        VStack(spacing: 0) {
            Spacer()

            VStack(spacing: 12) {
                Image(systemName: "cup.and.saucer.fill")
                    .font(.system(size: 72))
                    .foregroundStyle(Color.claudeSubtle)

                Text("Tinto")
                    .font(.system(size: 40, weight: .bold))
                    .fontDesign(.monospaced)
            }

            Spacer()

            VStack(spacing: 20) {
                if isGoogleSignInConfigured {
                    Button(action: handleGoogleSignIn) {
                        HStack(spacing: 8) {
                            Image("GoogleLogo")
                                .resizable()
                                .aspectRatio(contentMode: .fit)
                                .frame(width: 18, height: 18)
                            
                            Text("Sign in with Google")
                                .font(.body.weight(.medium))
                                .fontDesign(.default)
                                .foregroundStyle(colorScheme == .dark ? .white : .black)
                        }
                    }
                    .buttonStyle(GoogleSignInButtonStyle(colorScheme: colorScheme))
                    .frame(height: 50)
                    .clipShape(Capsule())
                    .overlay(Capsule().stroke(Color.claudeSubtle.opacity(0.4), lineWidth: 1))
                    .padding(.horizontal, 40)
                } else {
                    Text("Google Sign In not configured")
                        .foregroundStyle(.secondary)
                        .font(.subheadline)
                }

                SignInWithAppleButton(.signIn) { request in
                    request.requestedScopes = [.email]
                } onCompletion: { result in
                    handleAppleSignIn(result)
                }
                .signInWithAppleButtonStyle(colorScheme == .dark ? .black : .white)
                .frame(height: 50)
                .clipShape(Capsule())
                .overlay(Capsule().stroke(Color.claudeSubtle.opacity(0.4), lineWidth: 1))
                .padding(.horizontal, 40)

                if let errorMessage = authViewModel.errorMessage {
                    Text(errorMessage)
                        .font(.caption)
                        .foregroundStyle(Color.secondary)
                        .padding(.horizontal, 16)
                        .padding(.vertical, 10)
                        .background(Color.claudeSand)
                        .clipShape(RoundedRectangle(cornerRadius: 8))
                        .padding(.horizontal, 40)
                }

                Text("Don't have an account? Sign up above.")
                    .font(.subheadline)
                    .foregroundStyle(.secondary)
                    .multilineTextAlignment(.center)
                    .padding(.horizontal, 40)
            }
            .padding(.bottom, 48)
        }
        .background(Color.claudeBackground.ignoresSafeArea())
        .navigationTitle("")
        .overlay {
            if authViewModel.isLoading {
                Color.claudeInk.opacity(0.3)
                    .ignoresSafeArea()
                ProgressView()
                    .scaleEffect(1.5)
                    .tint(.claudeInk)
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

    private func handleAppleSignIn(_ result: Result<ASAuthorization, Error>) {
        switch result {
        case .success(let authorization):
            guard let appleIDCredential = authorization.credential as? ASAuthorizationAppleIDCredential,
                  let identityTokenData = appleIDCredential.identityToken,
                  let identityTokenString = String(data: identityTokenData, encoding: .utf8) else {
                authViewModel.errorMessage = "Failed to obtain Apple Identity Token"
                return
            }

            Task {
                authViewModel.isLoading = true
                authViewModel.errorMessage = nil
                do {
                    try await authViewModel.signInWithAppleToken(idToken: identityTokenString)
                } catch {
                    authViewModel.errorMessage = error.localizedDescription
                }
                authViewModel.isLoading = false
            }
        case .failure(let error):
            if let appleError = error as? ASAuthorizationError, appleError.code == .canceled {
                // Ignore cancellation
            } else {
                authViewModel.errorMessage = error.localizedDescription
            }
        }
    }
}

// MARK: - Name Edit Sheet

private struct NameEditSheet: View {
    let profileViewModel: ProfileViewModel
    @Environment(AuthenticationViewModel.self) private var authViewModel
    @Environment(\.dismiss) private var dismiss
    @State private var name: String

    init(profileViewModel: ProfileViewModel) {
        self.profileViewModel = profileViewModel
        self._name = State(initialValue: "")
    }

    var body: some View {
        NavigationStack {
            Form {
                Section {
                    TextField("Display name", text: $name)
                        .autocorrectionDisabled()
                } footer: {
                    if let error = profileViewModel.error {
                        Text(error)
                            .foregroundStyle(Color.claudeSubtle)
                    }
                }
            }
            .scrollContentBackground(.hidden)
            .background(Color.claudeBackground.ignoresSafeArea())
            .navigationTitle("Edit Name")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel") { dismiss() }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Save") {
                        Task {
                            await profileViewModel.updateName(name, authViewModel: authViewModel)
                            if profileViewModel.error == nil { dismiss() }
                        }
                    }
                    .disabled(name.trimmingCharacters(in: .whitespaces).isEmpty || profileViewModel.isLoading)
                }
            }
            .onAppear {
                name = authViewModel.currentUser?.name ?? ""
            }
        }
    }
}

// MARK: - Custom Button Styles

private struct GoogleSignInButtonStyle: ButtonStyle {
    var colorScheme: ColorScheme
    
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .background(backgroundColor(isPressed: configuration.isPressed))
    }
    
    private func backgroundColor(isPressed: Bool) -> Color {
        if colorScheme == .dark {
            return isPressed ? Color(white: 0.15) : Color.black
        } else {
            return isPressed ? Color(white: 0.9) : Color.white
        }
    }
}

// MARK: - Previews

#Preview("Not Authenticated") {
    let _ = GIDSignIn.sharedInstance.configuration = GIDConfiguration(clientID: "preview-id")
    let mockAuth = MockAuthenticationService()
    let authVM = AuthenticationViewModel(authService: mockAuth)
    let mockAPI = MockAPIClient()
    ProfileView(apiClient: mockAPI)
        .environment(authVM)
}

#Preview("Authenticated - Customer active") {
    let _ = GIDSignIn.sharedInstance.configuration = GIDConfiguration(clientID: "preview-id")
    let mockAuth = MockAuthenticationService()
    let authVM = AuthenticationViewModel(authService: mockAuth)
    let _ = authVM.currentUser = User(
        id: UUID(),
        email: "john.doe@example.com",
        name: "John",
        userTypes: [.customer]
    )
    let _ = authVM.activeRole = .customer
    let mockAPI = MockAPIClient()
    ProfileView(apiClient: mockAPI)
        .environment(authVM)
}

#Preview("Authenticated - Both roles, Business active") {
    let _ = GIDSignIn.sharedInstance.configuration = GIDConfiguration(clientID: "preview-id")
    let mockAuth = MockAuthenticationService()
    let authVM = AuthenticationViewModel(authService: mockAuth)
    let _ = authVM.currentUser = User(
        id: UUID(),
        email: "owner@coffeeshop.com",
        name: "Owner",
        userTypes: [.customer, .business]
    )
    let _ = authVM.activeRole = .business
    let mockAPI = MockAPIClient()
    ProfileView(apiClient: mockAPI)
        .environment(authVM)
}
