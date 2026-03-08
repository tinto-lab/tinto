//
//  ContentView.swift
//  TintoIOS
//
//  Created by Wei Wang on 07.12.25.
//

import SwiftUI
import CoreLocation
import Combine

class LocationManager: NSObject, ObservableObject, CLLocationManagerDelegate {
    private let manager = CLLocationManager()
    @Published var userLocation: CLLocationCoordinate2D?

    override init() {
        super.init()
        manager.delegate = self
        manager.requestWhenInUseAuthorization()
        manager.startUpdatingLocation()
    }

    func locationManager(_ manager: CLLocationManager, didUpdateLocations locations: [CLLocation]) {
        userLocation = locations.last?.coordinate
    }
}


struct AppView: View {
    @StateObject private var locationManager = LocationManager()
    private var userLocation: CLLocationCoordinate2D? {
        locationManager.userLocation
    }

    var body: some View {
        TabView {
            NavigationStack {
                ExploreView(
                    userLocation: userLocation
                )
            }
            .tabItem {
                Image(systemName: "globe.europe.africa")
                Text("Explore")
            }

            ScanView()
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
}

class MockLocationManager: LocationManager {
    override init() {
        super.init()
        self.userLocation = CLLocationCoordinate2D(latitude: 37.7749, longitude: -122.4194) // Example: San Francisco
    }
}

#Preview {
    AppView()
}

