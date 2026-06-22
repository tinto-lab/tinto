import Observation
import Foundation

@Observable
@MainActor
class CafeManagementViewModel {
    private let apiClient: APIClientProtocol

    init(apiClient: APIClientProtocol = APIClient.shared) {
        self.apiClient = apiClient
    }

    var cafes: [Cafe] = []
    var isLoading = false
    var error: String?

    func load() async {
        isLoading = true
        error = nil
        defer { isLoading = false }
        guard let url = URL(string: "\(Config.baseURL)/vendors/mine") else { return }
        do {
            let data = try await apiClient.get(url)
            cafes = try JSONDecoder().decode([Cafe].self, from: data)
        } catch {
            self.error = error.localizedDescription
        }
    }
}
