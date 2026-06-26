//
//  AboutView.swift
//  TintoIOS
//
//  Created by Wei Wang on 07.12.25.
//

import SwiftUI

struct AboutView: View {
    private var version: String {
        Bundle.main.infoDictionary?["CFBundleShortVersionString"] as? String ?? "—"
    }

    private var build: String {
        Bundle.main.infoDictionary?["CFBundleVersion"] as? String ?? "—"
    }

    var body: some View {
        VStack(spacing: 16) {
            Spacer()

            Image(systemName: "cup.and.saucer.fill")
                .font(.system(size: 64))
                .foregroundStyle(Color.claudeSubtle)

            Text("Tinto")
                .font(.system(size: 32, weight: .bold))
                .fontDesign(.monospaced)

            Text("Version \(version) (\(build))")
                .font(.subheadline)
                .foregroundStyle(Color.claudeSubtle)

            Spacer()
        }
        .frame(maxWidth: .infinity)
        .background(Color.claudeBackground.ignoresSafeArea())
        .navigationTitle("About")
        .navigationBarTitleDisplayMode(.inline)
    }
}

#Preview {
    NavigationStack {
        AboutView()
    }
}
