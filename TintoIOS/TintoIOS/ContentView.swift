//
//  ContentView.swift
//  TintoIOS
//
//  Created by Wei Wang on 07.12.25.
//

import SwiftUI

struct Cafe: Identifiable, Codable, Hashable {
    let id: UUID
    let name: String
    let address: String?
}

struct ContentView: View {
    @State private var status = "Tap the card"
    @State private var cafes: [Cafe] = []
    @State private var isLoadingCafes = false
    @State private var cafesError: String?

    var body: some View {
        TabView {
            ExploreView(cafes: $cafes, isLoadingCafes: $isLoadingCafes, cafesError: $cafesError, makeAPICall: { await makeAPICall(url: "") }, loadCafes: { await loadCafes() })
                .tabItem {
                    Image(systemName: "globe.europe.africa")
                    Text("Explore")
                }

            ScanView(status: $status, makeAPICall: { await makeAPICall(url: "") })
                .tabItem {
                    Image(systemName: "qrcode.viewfinder")
                    Text("Scan")
                }

            ProfileView()
                .tabItem {
                    Image(systemName: "person")
                    Text("Profile")
                }
        }
    }

    @MainActor private func loadCafes() async {
        isLoadingCafes = true
        cafesError = nil
        defer { isLoadingCafes = false }
        guard let url = URL(string: "http://localhost:8080/vendors/cafes") else {
            cafesError = "Invalid cafes URL"
            return
        }
        do {
            let (data, response) = try await URLSession.shared.data(from: url)
            if let http = response as? HTTPURLResponse, !(200..<300).contains(http.statusCode) {
                cafesError = "Server error: \(http.statusCode)"
                return
            }
            let decoded = try JSONDecoder().decode([Cafe].self, from: data)
            cafes = decoded
        } catch {
            cafesError = "Failed to load cafes: \(error.localizedDescription)"
        }
    }

    @MainActor private func makeAPICall(url: String) async {
        status = "Loading..."
        guard let url = URL(string: url) else {
            status = "Invalid URL"
            return
        }

        do {
            let (data, _) = try await URLSession.shared.data(from: url)
            if let responseString = String(data: data, encoding: .utf8) {
                status = "Response: \(responseString)"
            } else {
                status = "No data received"
            }
        } catch {
            status = "Error: \(error.localizedDescription)"
        }
    }
}

#Preview {
    ContentView()
}
