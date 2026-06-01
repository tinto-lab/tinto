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
    @State private var navigationState = AppNavigationState()
    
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
                .environment(navigationState)
                .environment(AuthTokenStore.shared)
                .preferredColorScheme(.light)
                .tint(.claudeInk)
                .fontDesign(.serif)
                .onOpenURL { url in
                    GIDSignIn.sharedInstance.handle(url)
                }
        }
    }
    

}
