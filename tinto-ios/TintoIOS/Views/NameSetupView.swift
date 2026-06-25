import SwiftUI

struct NameSetupView: View {
    @Environment(AuthenticationViewModel.self) private var authViewModel
    @State private var name = ""
    @State private var isLoading = false
    @State private var error: String?

    private let apiClient: APIClientProtocol

    private static let funnyNames = [
        "Mysterious Bean", "Sleepy Barista", "Cold Brew Ghost",
        "Espresso Enigma", "Flat White Phantom", "Caramel Wanderer",
        "Double Shot Dave", "Latte Artist Unknown", "The Decaf Rebel",
        "Oat Milk Oracle", "Lungo Lurker", "Cortado Cryptid",
    ]

    init(apiClient: APIClientProtocol = APIClient.shared) {
        self.apiClient = apiClient
    }

    var body: some View {
        NavigationStack {
            VStack(spacing: 0) {
                Spacer()

                VStack(spacing: 24) {
                    VStack(spacing: 8) {
                        Text("What should we call you?")
                            .font(.title2.bold())
                            .multilineTextAlignment(.center)

                        Text("Your name appears on reviews. You can change it anytime in Profile.")
                            .font(.subheadline)
                            .foregroundStyle(Color.claudeSubtle)
                            .multilineTextAlignment(.center)
                    }
                    .padding(.horizontal, 32)

                    TextField("Display name", text: $name)
                        .textFieldStyle(.plain)
                        .padding(.horizontal, 16)
                        .padding(.vertical, 14)
                        .background(Color.claudeSand)
                        .clipShape(RoundedRectangle(cornerRadius: 12))
                        .padding(.horizontal, 32)
                        .autocorrectionDisabled()
                        .onSubmit { Task { await submit(name: name) } }

                    if let error {
                        Text(error)
                            .font(.caption)
                            .foregroundStyle(Color.claudeSubtle)
                            .multilineTextAlignment(.center)
                            .padding(.horizontal, 32)
                    }
                }

                Spacer()

                VStack(spacing: 16) {
                    Button {
                        Task { await submit(name: name) }
                    } label: {
                        Group {
                            if isLoading {
                                ProgressView().tint(.white)
                            } else {
                                Text("Continue")
                                    .font(.body.bold())
                            }
                        }
                        .frame(maxWidth: .infinity)
                        .frame(height: 50)
                        .background(name.trimmingCharacters(in: .whitespaces).isEmpty ? Color.claudeSubtle : Color.claudeInk)
                        .foregroundStyle(.white)
                        .clipShape(Capsule())
                    }
                    .disabled(name.trimmingCharacters(in: .whitespaces).isEmpty || isLoading)
                    .padding(.horizontal, 32)

                    Button {
                        let funny = Self.funnyNames.randomElement() ?? "Mysterious Bean"
                        Task { await submit(name: funny) }
                    } label: {
                        Text("Skip for now")
                            .font(.subheadline)
                            .foregroundStyle(Color.claudeSubtle)
                    }
                    .disabled(isLoading)
                    .padding(.bottom, 48)
                }
            }
            .background(Color.claudeBackground.ignoresSafeArea())
            .navigationTitle("Welcome to Tinto")
            .navigationBarTitleDisplayMode(.inline)
            .interactiveDismissDisabled()
        }
    }

    private func submit(name: String) async {
        let trimmed = name.trimmingCharacters(in: .whitespaces)
        guard !trimmed.isEmpty, let user = authViewModel.currentUser,
              let url = URL(string: "\(Config.baseURL)/users/\(user.id)") else { return }

        struct Body: Encodable { let name: String }
        guard let json = try? JSONEncoder().encode(Body(name: trimmed)) else { return }

        isLoading = true
        error = nil
        defer { isLoading = false }

        do {
            let data = try await apiClient.patch(url, json: json)
            let updated = try JSONDecoder().decode(User.self, from: data)
            await MainActor.run { authViewModel.updateUser(updated) }
        } catch let apiError as APIClient.APIError {
            error = apiError.message
        } catch {
            self.error = error.localizedDescription
        }
    }
}

#Preview {
    let mockAuth = MockAuthenticationService()
    let authVM = AuthenticationViewModel(authService: mockAuth)
    let _ = authVM.currentUser = User(
        id: UUID(),
        email: "new@example.com",
        name: nil,
        userTypes: [.customer]
    )
    NameSetupView()
        .environment(authVM)
}
