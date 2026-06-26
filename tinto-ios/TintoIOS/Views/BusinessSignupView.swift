//
//  BusinessSignupView.swift
//  TintoIOS
//
//  In-app "Become an Owner" application form. Collects business info and
//  opens the system mail composer addressed to the Tinto team. The user's
//  account ID is included (read-only) so the application can be matched to
//  the account when the BUSINESS role is granted.
//

import SwiftUI
import MessageUI

struct BusinessSignupView: View {
    @Environment(AuthenticationViewModel.self) private var authViewModel
    @Environment(\.openURL) private var openURL
    @Environment(\.dismiss) private var dismiss

    private static let recipient = "wwang107@gmail.com"

    @State private var cafeName = ""
    @State private var ownerName = ""
    @State private var email = ""
    @State private var phone = ""
    @State private var address = ""
    @State private var website = ""

    @State private var showMailComposer = false
    @State private var showNoMailAlert = false

    private var userId: String {
        authViewModel.currentUser?.id.uuidString ?? ""
    }

    private var isValid: Bool {
        ![cafeName, ownerName, email, phone, address]
            .contains { $0.trimmingCharacters(in: .whitespaces).isEmpty }
    }

    var body: some View {
        NavigationStack {
            Form {
                Section("Account") {
                    LabeledContent("User ID", value: userId)
                        .foregroundStyle(Color.claudeSubtle)
                        .textSelection(.enabled)
                }

                Section("Business") {
                    TextField("Café name", text: $cafeName)
                        .foregroundStyle(Color.claudeInk)
                    TextField("Owner name", text: $ownerName)
                        .foregroundStyle(Color.claudeInk)
                        .textContentType(.name)
                    TextField("Website or Instagram (optional)", text: $website)
                        .foregroundStyle(Color.claudeInk)
                        .keyboardType(.URL)
                        .autocorrectionDisabled()
                        .textInputAutocapitalization(.never)
                }

                Section("Contact") {
                    TextField("Email", text: $email)
                        .foregroundStyle(Color.claudeInk)
                        .keyboardType(.emailAddress)
                        .autocorrectionDisabled()
                        .textInputAutocapitalization(.never)
                    TextField("Phone", text: $phone)
                        .foregroundStyle(Color.claudeInk)
                        .keyboardType(.phonePad)
                    TextField("Business address", text: $address)
                        .foregroundStyle(Color.claudeInk)
                }

                Section {
                    Text("We'll review your application and reach out to get you set up.")
                        .font(.caption)
                        .foregroundStyle(Color.claudeSubtle)
                }
            }
            .scrollContentBackground(.hidden)
            .background(Color.claudeBackground.ignoresSafeArea())
            .navigationTitle("Become an Owner")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel") { dismiss() }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Submit") { submit() }
                        .bold()
                        .disabled(!isValid)
                }
            }
            .onAppear {
                if email.isEmpty { email = authViewModel.currentUser?.email ?? "" }
                if ownerName.isEmpty { ownerName = authViewModel.currentUser?.name ?? "" }
            }
            .sheet(isPresented: $showMailComposer) {
                MailComposeView(
                    recipient: Self.recipient,
                    subject: mailSubject,
                    body: mailBody
                ) { result in
                    showMailComposer = false
                    if case .sent = result { dismiss() }
                }
            }
            .alert("No Mail Account", isPresented: $showNoMailAlert) {
                Button("OK", role: .cancel) {}
            } message: {
                Text("Set up the Mail app, or email us directly at \(Self.recipient).")
            }
        }
    }

    // MARK: - Submission

    private var mailSubject: String {
        "Tinto Business Signup — \(cafeName.trimmingCharacters(in: .whitespaces))"
    }

    private var mailBody: String {
        var lines = [
            "User ID:      \(userId)",
            "Café name:    \(cafeName.trimmingCharacters(in: .whitespaces))",
            "Owner name:   \(ownerName.trimmingCharacters(in: .whitespaces))",
            "Email:        \(email.trimmingCharacters(in: .whitespaces))",
            "Phone:        \(phone.trimmingCharacters(in: .whitespaces))",
            "Address:      \(address.trimmingCharacters(in: .whitespaces))",
        ]
        let trimmedWebsite = website.trimmingCharacters(in: .whitespaces)
        if !trimmedWebsite.isEmpty {
            lines.append("Website:      \(trimmedWebsite)")
        }
        return lines.joined(separator: "\n")
    }

    private func submit() {
        guard isValid else { return }
        if MFMailComposeViewController.canSendMail() {
            showMailComposer = true
        } else if let url = mailtoURL {
            openURL(url) { accepted in
                if accepted { dismiss() } else { showNoMailAlert = true }
            }
        } else {
            showNoMailAlert = true
        }
    }

    private var mailtoURL: URL? {
        var components = URLComponents()
        components.scheme = "mailto"
        components.path = Self.recipient
        components.queryItems = [
            URLQueryItem(name: "subject", value: mailSubject),
            URLQueryItem(name: "body", value: mailBody),
        ]
        return components.url
    }
}

// MARK: - Mail Composer Wrapper

private struct MailComposeView: UIViewControllerRepresentable {
    let recipient: String
    let subject: String
    let body: String
    let onFinish: (MFMailComposeResult) -> Void

    func makeUIViewController(context: Context) -> MFMailComposeViewController {
        let controller = MFMailComposeViewController()
        controller.mailComposeDelegate = context.coordinator
        controller.setToRecipients([recipient])
        controller.setSubject(subject)
        controller.setMessageBody(body, isHTML: false)
        return controller
    }

    func updateUIViewController(_ uiViewController: MFMailComposeViewController, context: Context) {}

    func makeCoordinator() -> Coordinator { Coordinator(onFinish: onFinish) }

    final class Coordinator: NSObject, MFMailComposeViewControllerDelegate {
        let onFinish: (MFMailComposeResult) -> Void

        init(onFinish: @escaping (MFMailComposeResult) -> Void) {
            self.onFinish = onFinish
        }

        func mailComposeController(
            _ controller: MFMailComposeViewController,
            didFinishWith result: MFMailComposeResult,
            error: Error?
        ) {
            onFinish(result)
        }
    }
}

#Preview {
    let mockAuth = MockAuthenticationService()
    let authVM = AuthenticationViewModel(authService: mockAuth)
    authVM.currentUser = User(
        id: UUID(),
        email: "jane@example.com",
        name: "Jane",
        userTypes: [.customer]
    )
    return BusinessSignupView()
        .environment(authVM)
}
