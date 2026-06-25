import SwiftUI
import Observation

@Observable
class ProfileViewModel {
    private let apiClient: APIClientProtocol

    init(apiClient: APIClientProtocol = APIClient.shared) {
        self.apiClient = apiClient
    }

    var isLoading = false
    var error: String?

    @MainActor func signOut(authViewModel: AuthenticationViewModel) {
        authViewModel.signOut()
    }

    @MainActor func updateName(_ name: String, authViewModel: AuthenticationViewModel) async {
        guard let user = authViewModel.currentUser,
              let url = URL(string: "\(Config.baseURL)/users/\(user.id)") else { return }
        struct Body: Encodable { let name: String }
        guard let json = try? JSONEncoder().encode(Body(name: name)) else { return }
        isLoading = true
        error = nil
        defer { isLoading = false }
        do {
            let data = try await apiClient.patch(url, json: json)
            authViewModel.updateUser(try JSONDecoder().decode(User.self, from: data))
        } catch let apiError as APIClient.APIError where apiError.statusCode == 404 {
            authViewModel.signOut()
        } catch {
            self.error = error.localizedDescription
        }
    }

    @MainActor func addRole(_ role: User.UserType, authViewModel: AuthenticationViewModel) async {
        guard let user = authViewModel.currentUser,
              let url = URL(string: "\(Config.baseURL)/users/\(user.id)/roles") else { return }
        struct Body: Encodable { let role: String }
        guard let json = try? JSONEncoder().encode(Body(role: role.rawValue)) else { return }
        isLoading = true
        error = nil
        defer { isLoading = false }
        do {
            let data = try await apiClient.post(url, json: json)
            authViewModel.updateUser(try JSONDecoder().decode(User.self, from: data))
            authViewModel.setActiveRole(role)
        } catch let apiError as APIClient.APIError where apiError.statusCode == 404 {
            authViewModel.signOut()
        } catch {
            self.error = error.localizedDescription
        }
    }
}
