//
//  MoreView.swift
//  TintoIOS
//
//  Created by Wei Wang on 07.12.25.
//

import SwiftUI
import MessageUI

struct MoreView: View {
    @Environment(\.openURL) private var openURL
    @State private var showMailComposer = false
    @State private var showNoMailAlert = false
    @State private var showPrivacy = false
    @State private var showTerms = false

    private static let supportEmail = "wwang107@gmail.com"
    private static let mailSubject = "Tinto Support"
    private static let privacyURL = URL(string: "https://wwang107.github.io/tinto-privacy/")!
    private static let termsURL = URL(string: "https://wwang107.github.io/tinto-privacy/support")!

    var body: some View {
        NavigationStack {
            List {
                NavigationLink {
                    SettingsView()
                } label: {
                    Label("Settings", systemImage: "gearshape")
                }

                NavigationLink {
                    AboutView()
                } label: {
                    Label("About", systemImage: "info.circle")
                }

                Button {
                    contactSupport()
                } label: {
                    Label("Help & Support", systemImage: "questionmark.circle")
                        .foregroundStyle(Color.claudeInk)
                }

                Button { showPrivacy = true } label: {
                    Label("Privacy Policy", systemImage: "doc.text")
                        .foregroundStyle(Color.claudeInk)
                }

                Button { showTerms = true } label: {
                    Label("Terms of Service", systemImage: "doc.plaintext")
                        .foregroundStyle(Color.claudeInk)
                }
            }
            .scrollContentBackground(.hidden)
            .background(Color.claudeBackground.ignoresSafeArea())
            .navigationTitle("More")
        }
        .sheet(isPresented: $showMailComposer) {
            MailComposeView(
                recipient: Self.supportEmail,
                subject: Self.mailSubject,
                body: ""
            ) { _ in showMailComposer = false }
        }
        .sheet(isPresented: $showPrivacy) {
            SafariView(url: Self.privacyURL)
        }
        .sheet(isPresented: $showTerms) {
            SafariView(url: Self.termsURL)
        }
        .alert("No email account", isPresented: $showNoMailAlert) {
            Button("OK", role: .cancel) {}
        } message: {
            Text("Set up Mail, or email us at \(Self.supportEmail).")
        }
    }

    private func contactSupport() {
        if MFMailComposeViewController.canSendMail() {
            showMailComposer = true
        } else if let url = mailtoURL {
            openURL(url) { accepted in
                if !accepted { showNoMailAlert = true }
            }
        } else {
            showNoMailAlert = true
        }
    }

    private var mailtoURL: URL? {
        var components = URLComponents()
        components.scheme = "mailto"
        components.path = Self.supportEmail
        components.queryItems = [URLQueryItem(name: "subject", value: Self.mailSubject)]
        return components.url
    }
}

#Preview {
    MoreView()
}
