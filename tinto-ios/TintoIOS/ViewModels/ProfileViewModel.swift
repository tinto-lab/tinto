import SwiftUI
import Observation

@Observable
class ProfileViewModel {
    var isLoading = false
    var error: String?

    @MainActor func signOut(authViewModel: AuthenticationViewModel) {
        authViewModel.signOut()
    }

    @MainActor func addRole(_ role: User.UserType, authViewModel: AuthenticationViewModel) async {
        guard let user = authViewModel.currentUser else { return }
        guard let url = URL(string: "\(Config.baseURL)/users/\(user.id)/roles") else { return }

        var request = URLRequest(url: url)
        request.httpMethod = "POST"
        request.setValue("application/json", forHTTPHeaderField: "Content-Type")
        if let token = AuthTokenStore.shared.token {
            request.setValue("Bearer \(token)", forHTTPHeaderField: "Authorization")
        }
        request.httpBody = try? JSONEncoder().encode(["role": role.rawValue])

        isLoading = true
        error = nil
        defer { isLoading = false }

        do {
            let (data, response) = try await URLSession.shared.data(for: request)
            guard let http = response as? HTTPURLResponse else {
                error = "Failed to add role"
                return
            }
            if http.statusCode == 404 {
                authViewModel.signOut()
                return
            }
            guard http.statusCode == 200 else {
                error = "Failed to add role"
                return
            }
            authViewModel.updateUser(try JSONDecoder().decode(User.self, from: data))
            authViewModel.setActiveRole(role)
        } catch {
            self.error = error.localizedDescription
        }
    }
}
