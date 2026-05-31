import Observation
import Foundation

@Observable
@MainActor
class VendorManagementViewModel {
    var vendors: [Vendor] = []
    var isLoading = false
    var error: String?

    func load() async {
        isLoading = true
        error = nil
        defer { isLoading = false }
        guard let url = URL(string: "\(Config.baseURL)/vendors/mine") else { return }
        do {
            let data = try await APIClient.shared.get(url)
            vendors = try JSONDecoder().decode([Vendor].self, from: data)
        } catch {
            self.error = error.localizedDescription
        }
    }
}
