import SwiftUI
import Observation

@Observable
class ProfileViewModel {
    var user: User?
    var isLoading = false
    var error: String?

    // TODO: replace with stored userId after login is implemented
    private let userId = "00000000-0000-0000-0000-000000000001"

    init(previewUser: User? = nil) {
        self.user = previewUser
    }

    @MainActor func signOut(authViewModel: AuthenticationViewModel) {
        authViewModel.signOut()
    }

    @MainActor func switchAccountType() async {
        guard let user else { return }
        let target: User.UserType = user.userType == .business ? .customer : .business

        guard let url = URL(string: "\(Config.baseURL)/users/\(userId)/type") else { return }
        var request = URLRequest(url: url)
        request.httpMethod = "PATCH"
        request.setValue("application/json", forHTTPHeaderField: "Content-Type")
        if let token = AuthTokenStore.shared.token {
            request.setValue("Bearer \(token)", forHTTPHeaderField: "Authorization")
        }
        request.httpBody = try? JSONEncoder().encode(["user_type": target.rawValue])

        isLoading = true
        error = nil
        defer { isLoading = false }

        do {
            let (data, _) = try await URLSession.shared.data(for: request)
            self.user = try JSONDecoder().decode(User.self, from: data)
        } catch {
            self.error = error.localizedDescription
        }
    }

    @MainActor func loadProfile() async {
        guard let url = URL(string: "\(Config.baseURL)/users/\(userId)") else {
            error = "Invalid URL"
            return
        }

        isLoading = true
        error = nil
        defer { isLoading = false }

        do {
            var request = URLRequest(url: url)
            if let token = AuthTokenStore.shared.token {
                request.setValue("Bearer \(token)", forHTTPHeaderField: "Authorization")
            }
            let (data, _) = try await URLSession.shared.data(for: request)
            user = try JSONDecoder().decode(User.self, from: data)
        } catch {
            self.error = error.localizedDescription
        }
    }
}
