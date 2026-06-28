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
    @State private var showBusinessSignup = false
    @State private var showDeleteConfirmation = false
    @State private var showNameEdit = false
    @State private var showEmailAuth = false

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
                    Picker("Mode", selection: Binding(
                        get: { authViewModel.activeMode ?? .customer },
                        set: { selected in
                            if selected == .business && !user.isBusiness {
                                showBusinessSignup = true
                            } else {
                                authViewModel.setActiveMode(selected)
                            }
                        }
                    )) {
                        Text("Customer").tag(UserMode.customer)
                        Text("Owner").tag(UserMode.business)
                    }
                    .pickerStyle(.segmented)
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
        .sheet(isPresented: $showBusinessSignup) {
            BusinessSignupView()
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

                // Email/password is a secondary path — kept deliberately muted so
                // Apple/Google remain the primary, recommended options.
                Button {
                    authViewModel.errorMessage = nil
                    showEmailAuth = true
                } label: {
                    Text("Sign in with email")
                        .font(.footnote)
                        .foregroundStyle(Color.claudeSubtle)
                        .underline()
                }
                .padding(.top, 4)
            }
            .padding(.bottom, 48)
        }
        .background(Color.claudeBackground.ignoresSafeArea())
        .navigationTitle("")
        .sheet(isPresented: $showEmailAuth) {
            EmailAuthSheet()
        }
        .overlay {
            if authViewModel.isLoading && !showEmailAuth {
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
                    authViewModel.errorMessage = error.userFacingMessage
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

// MARK: - Email / Password Sheet

private let emailPasswordMinLength = 8

/// Secondary email + password sign-in / registration flow, presented as a sheet so
/// it stays out of the way of the primary Apple/Google options. Owns all of its
/// field state locally (per the UI-state-ownership rule) and reaches the auth view
/// model through the environment. Surfaces server errors prominently and dismisses
/// itself on a successful sign-in.
private struct EmailAuthSheet: View {
    @Environment(\.dismiss) private var dismiss
    @Environment(AuthenticationViewModel.self) private var authViewModel

    @State private var email = ""
    @State private var password = ""
    @State private var name = ""
    @State private var isRegistering = false
    @State private var isSubmitting = false

    private var canSubmit: Bool {
        !email.trimmingCharacters(in: .whitespaces).isEmpty
            && !password.isEmpty
            && !isSubmitting
    }

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 16) {
                    Picker("", selection: $isRegistering) {
                        Text("Sign In").tag(false)
                        Text("Create Account").tag(true)
                    }
                    .pickerStyle(.segmented)
                    .onChange(of: isRegistering) { _, _ in authViewModel.errorMessage = nil }

                    if isRegistering {
                        HStack(alignment: .top, spacing: 10) {
                            Image(systemName: "exclamationmark.triangle.fill")
                                .foregroundStyle(Color.claudeCrail)
                            Text("Tinto can't reset forgotten passwords yet. If you lose this password, getting back into your account needs manual review, takes time, and isn't guaranteed. For the most reliable access, sign in with Apple or Google instead.")
                                .font(.footnote)
                                .foregroundStyle(Color.claudeInk)
                                .frame(maxWidth: .infinity, alignment: .leading)
                        }
                        .padding(12)
                        .background(Color.claudeSand)
                        .clipShape(RoundedRectangle(cornerRadius: 10))
                    }

                    if isRegistering {
                        field("Name (optional)", text: $name)
                            .textContentType(.name)
                    }

                    field("Email", text: $email)
                        .textContentType(.emailAddress)
                        .keyboardType(.emailAddress)
                        .textInputAutocapitalization(.never)
                        .autocorrectionDisabled()

                    field("Password", text: $password, secure: true)
                        .textContentType(isRegistering ? .newPassword : .password)

                    if isRegistering {
                        Text("Use at least \(emailPasswordMinLength) characters.")
                            .font(.caption)
                            .foregroundStyle(Color.claudeSubtle)
                            .frame(maxWidth: .infinity, alignment: .leading)
                    }

                    if let errorMessage = authViewModel.errorMessage {
                        Text(errorMessage)
                            .font(.callout)
                            .foregroundStyle(Color.claudeCrail)
                            .frame(maxWidth: .infinity, alignment: .leading)
                            .padding(12)
                            .background(Color.claudeSand)
                            .clipShape(RoundedRectangle(cornerRadius: 10))
                    }

                    Button(action: submit) {
                        ZStack {
                            Text(isRegistering ? "Create Account" : "Sign In")
                                .opacity(isSubmitting ? 0 : 1)
                            if isSubmitting {
                                ProgressView().tint(Color.claudeBackground)
                            }
                        }
                        .font(.body.weight(.semibold))
                        .foregroundStyle(Color.claudeBackground)
                        .frame(maxWidth: .infinity)
                        .frame(height: 50)
                        .background(Color.claudeInk.opacity(canSubmit ? 1 : 0.4))
                        .clipShape(Capsule())
                    }
                    .disabled(!canSubmit)
                    .padding(.top, 4)
                }
                .padding(24)
            }
            .scrollBounceBehavior(.basedOnSize)
            .background(Color.claudeBackground.ignoresSafeArea())
            .navigationTitle(isRegistering ? "Create Account" : "Sign In")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel") { dismiss() }
                        .tint(Color.claudeInk)
                }
            }
        }
        .onDisappear { authViewModel.errorMessage = nil }
    }

    private func field(_ placeholder: String, text: Binding<String>, secure: Bool = false) -> some View {
        Group {
            if secure {
                SecureField(placeholder, text: text)
            } else {
                TextField(placeholder, text: text)
            }
        }
        .foregroundStyle(Color.claudeInk)
        .padding(.horizontal, 16)
        .frame(height: 50)
        .background(Color.claudeSand)
        .clipShape(RoundedRectangle(cornerRadius: 12))
    }

    private func submit() {
        let trimmedEmail = email.trimmingCharacters(in: .whitespaces)
        let trimmedName = name.trimmingCharacters(in: .whitespaces)
        Task {
            isSubmitting = true
            authViewModel.errorMessage = nil
            if isRegistering {
                await authViewModel.signUpWithEmail(
                    email: trimmedEmail,
                    password: password,
                    name: trimmedName.isEmpty ? nil : trimmedName
                )
            } else {
                await authViewModel.signInWithEmail(email: trimmedEmail, password: password)
            }
            isSubmitting = false
            // Success flips authentication on; close the sheet so the authenticated UI shows.
            if authViewModel.isAuthenticated {
                dismiss()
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
        roles: []
    )
    let _ = authVM.activeMode = .customer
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
        roles: [.business]
    )
    let _ = authVM.activeMode = .business
    let mockAPI = MockAPIClient()
    ProfileView(apiClient: mockAPI)
        .environment(authVM)
}
