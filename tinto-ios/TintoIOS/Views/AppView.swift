//
//  AppView.swift
//  TintoIOS
//
//  Created by Wei Wang on 07.12.25.
//

import SwiftUI

struct AppView: View {
    @Environment(AuthenticationViewModel.self) private var authViewModel

    var body: some View {
        TabView {
            Tab("Explore", systemImage: "map") {
                ExploreView(userLocation: nil)
            }

            if authViewModel.activeRole == .customer {
                Tab("Scan", systemImage: "camera.viewfinder") {
                    ScanView()
                }
            } else if authViewModel.activeRole == .business {
                Tab("QR Code", systemImage: "qrcode") {
                    QRCodeView()
                }
            }

            Tab("Profile", systemImage: "person.circle") {
                ProfileView()
            }
        }
    }
}

#Preview {
    AppView()
        .environment(AuthenticationViewModel())
}
