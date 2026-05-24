//
//  TintoIOSApp.swift
//  TintoIOS
//
//  Created by Wei Wang on 07.12.25.
//

import SwiftUI
import GoogleSignIn

@main
struct TintoIOSApp: App {
    @State private var authViewModel = AuthenticationViewModel()
    
    init() {
        // Configure Google Sign In when app launches
        configureGoogleSignIn()
    }
    
    private func configureGoogleSignIn() {
        if let clientID = Bundle.main.object(forInfoDictionaryKey: "GIDClientID") as? String {
            let config = GIDConfiguration(clientID: clientID)
            GIDSignIn.sharedInstance.configuration = config
            print("✅ Google Sign In configured from Info.plist")
            return
        }
        
        print("ℹ️ Google Sign In not configured")
    }
    
    var body: some Scene {
        WindowGroup {
            AppView()
                .environment(authViewModel)
                .onOpenURL { url in
                    // Handle the Google Sign In callback URL
                    GIDSignIn.sharedInstance.handle(url)
                }
        }
    }
    
    // Helper to get Client ID from GoogleService-Info.plist
    private func getGoogleClientID() -> String? {
        guard let path = Bundle.main.path(forResource: "GoogleService-Info", ofType: "plist"),
              let dict = NSDictionary(contentsOfFile: path) else {
            print("⚠️ GoogleService-Info.plist not found")
            return nil
        }
        
        // Google's plist uses CLIENT_ID, but sometimes it might be under a different key
        if let clientID = dict["CLIENT_ID"] as? String {
            return clientID
        }
        
        // Try alternative key names
        if let clientID = dict["GIDClientID"] as? String {
            return clientID
        }
        
        if let clientID = dict["GOOGLE_APP_ID"] as? String {
            return clientID
        }
        
        print("⚠️ GoogleService-Info.plist found but missing CLIENT_ID key")
        print("   Available keys: \(dict.allKeys)")
        return nil
    }
}
