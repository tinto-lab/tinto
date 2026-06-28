//
//  AppView.swift
//  TintoIOS
//
//  Created by Wei Wang on 07.12.25.
//

import SwiftUI

struct AppView: View {
    @Environment(AuthenticationViewModel.self) private var authViewModel
    @Environment(AppNavigationState.self) private var navigationState
    @Environment(AuthTokenStore.self) private var authTokenStore
    @Environment(\.scenePhase) private var scenePhase
    @State private var expiryBannerDismissed = false

    private static let expiryWarningWindow: TimeInterval = 5 * 60 // 5 minutes

    private var showsExpiryBanner: Bool {
        guard authViewModel.isAuthenticated, !expiryBannerDismissed,
              let expiresAt = authTokenStore.tokenExpiresAt else { return false }
        return expiresAt > .now && expiresAt <= .now.addingTimeInterval(Self.expiryWarningWindow)
    }

    var body: some View {
        @Bindable var navigationState = navigationState
        VStack(spacing: 0) {
            if showsExpiryBanner {
                SessionExpiryBanner(
                    isRenewing: authViewModel.isLoading,
                    onRenew: {
                        Task {
                            switch authViewModel.loginProvider {
                            case "apple":
                                await authViewModel.signInWithApple()
                            case "email":
                                // No stored password to silently re-authenticate with:
                                // reset auth state and send the user to the sign-in screen.
                                authViewModel.handleSessionExpiry()
                                navigationState.selectedTab = .profile
                            default:
                                await authViewModel.signInWithGoogle()
                            }
                        }
                    },
                    onDismiss: { expiryBannerDismissed = true }
                )
            }
            tabs
        }
        .sheet(isPresented: Binding(
            get: { authViewModel.needsNameSetup },
            set: { _ in }
        )) {
            NameSetupView()
        }
        .task {
            // Token already past its exp at launch: don't wait for the first
            // 401 — reset auth state and land on the sign-in screen now.
            if authViewModel.isAuthenticated,
               let expiresAt = authTokenStore.tokenExpiresAt,
               expiresAt <= .now {
                authViewModel.handleSessionExpiry()
                navigationState.selectedTab = .profile
            }
        }
    }

    private var tabs: some View {
        @Bindable var navigationState = navigationState
        return TabView(selection: $navigationState.selectedTab) {
            if authViewModel.activeMode == .business {
                Tab("My Cafes", systemImage: "mug", value: AppTab.cafeManagement) {
                    CafeManagementView()
                }
            } else {
                Tab("Explore", systemImage: "map", value: AppTab.explore) {
                    ExploreView(userLocation: nil)
                }
            }

            if authViewModel.activeMode == .customer {
                Tab("Check-in", systemImage: "checkmark.seal", value: AppTab.scan) {
                    ScanView()
                }
            } else if authViewModel.activeMode == .business {
                Tab("Check-in", systemImage: "checkmark.seal", value: AppTab.qrCode) {
                    QRCodeView()
                }
            }

            Tab("Profile", systemImage: "person.circle", value: AppTab.profile) {
                ProfileView()
            }
            
            Tab("More", systemImage: "ellipsis", value: AppTab.more) {
                MoreView()
            }
        }
        .onChange(of: scenePhase) { _, newPhase in
            if newPhase == .active && authViewModel.isAuthenticated {
                Task { await authViewModel.refreshCurrentUser() }
            }
        }
        .onChange(of: authTokenStore.token) { _, newToken in
            if newToken != nil {
                // A fresh token starts a fresh session — a dismissal from the
                // previous session no longer applies.
                expiryBannerDismissed = false
            }
            // Token cleared by APIClient on a 401 (or any external invalidation)
            // while the UI still shows a signed-in user: reset auth state and
            // land on the sign-in screen.
            if newToken == nil && authViewModel.isAuthenticated {
                authViewModel.handleSessionExpiry()
                navigationState.selectedTab = .profile
            }
        }
    }
}

private struct SessionExpiryBanner: View {
    let isRenewing: Bool
    let onRenew: () -> Void
    let onDismiss: () -> Void

    var body: some View {
        HStack(spacing: 12) {
            Image(systemName: "exclamationmark.triangle.fill")
                .font(.subheadline)
                .foregroundStyle(Color.claudeCrail)

            Text("Your session expires soon.")
                .font(.subheadline)
                .foregroundStyle(Color.claudeInk)

            Spacer()

            Button(action: onRenew) {
                if isRenewing {
                    ProgressView()
                        .tint(Color.claudeCrail)
                } else {
                    Text("Renew")
                        .font(.subheadline.bold())
                        .foregroundStyle(Color.claudeCrail)
                }
            }
            .disabled(isRenewing)

            Button(action: onDismiss) {
                Image(systemName: "xmark")
                    .font(.caption.weight(.bold))
                    .foregroundStyle(Color.claudeSubtle)
            }
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 12)
        .background(Color.claudeCrail.opacity(0.12), in: RoundedRectangle(cornerRadius: 12))
        .padding(.horizontal, 16)
        .padding(.vertical, 8)
        .background(Color.claudeBackground)
    }
}

#Preview("Customer") {
    AppView()
        .environment(AuthenticationViewModel())
        .environment(AppNavigationState())
        .environment(AuthTokenStore.shared)
}

#Preview("Business Owner") {
    let authVM = AuthenticationViewModel()
    authVM.currentUser = User(
        id: UUID(),
        email: "owner@example.com",
        name: "Alex Owner",
        roles: [.business]
    )
    authVM.activeMode = .business
    return AppView()
        .environment(authVM)
        .environment(AppNavigationState())
        .environment(AuthTokenStore.shared)
}
