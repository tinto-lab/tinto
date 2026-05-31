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

    var body: some View {
        @Bindable var navigationState = navigationState
        TabView(selection: $navigationState.selectedTab) {
            if authViewModel.activeRole == .business {
                Tab("Vendors", systemImage: "storefront", value: AppTab.vendorManagement) {
                    VendorManagementView()
                }
            } else {
                Tab("Explore", systemImage: "map", value: AppTab.explore) {
                    ExploreView(userLocation: nil)
                }
            }

            if authViewModel.activeRole == .customer {
                Tab("Scan", systemImage: "camera.viewfinder", value: AppTab.scan) {
                    ScanView()
                }
            } else if authViewModel.activeRole == .business {
                Tab("QR Code", systemImage: "qrcode", value: AppTab.qrCode) {
                    QRCodeView()
                }
            }

            Tab("Profile", systemImage: "person.circle", value: AppTab.profile) {
                ProfileView()
            }
        }
    }
}

#Preview {
    AppView()
        .environment(AuthenticationViewModel())
        .environment(AppNavigationState())
        .environment(AuthTokenStore.shared)
}
