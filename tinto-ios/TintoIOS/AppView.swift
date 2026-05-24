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
            
            Tab("Scan", systemImage: "camera.viewfinder") {
                ScanView()
            }
            
            Tab("Profile", systemImage: "person.circle") {
                ProfileView()
            }
        }
    }
}

struct ScanView: View {
    var body: some View {
        NavigationStack {
            Text("Scan View")
                .navigationTitle("Scan")
        }
    }
}

#Preview {
    AppView()
        .environment(AuthenticationViewModel())
}
