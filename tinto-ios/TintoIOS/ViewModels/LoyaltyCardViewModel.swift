import Foundation
import Observation

@Observable
@MainActor
class LoyaltyCardViewModel {
    private let apiClient: APIClientProtocol

    init(apiClient: APIClientProtocol = APIClient.shared) {
        self.apiClient = apiClient
    }

    var cards: [LoyaltyCard] = []
    var isLoading = false
    var error: String?

    func load(vendorId: UUID, statuses: [String]? = nil) async {
        isLoading = true
        error = nil
        defer { isLoading = false }
        var components = URLComponents(string: "\(Config.baseURL)/loyalty/cards/mine")
        var queryItems = [URLQueryItem(name: "vendorId", value: vendorId.uuidString)]
        statuses?.forEach { queryItems.append(URLQueryItem(name: "status", value: $0)) }
        components?.queryItems = queryItems
        guard let url = components?.url else { return }
        do {
            let data = try await apiClient.get(url)
            cards = try JSONDecoder.api.decode([LoyaltyCard].self, from: data)
        } catch {
            self.error = error.localizedDescription
        }
    }

    func redeem(cardId: UUID, vendorId: UUID) async {
        guard let url = URL(string: "\(Config.baseURL)/loyalty/cards/\(cardId.uuidString)/redeem") else { return }
        do {
            _ = try await apiClient.post(url)
            await load(vendorId: vendorId)
        } catch {
            self.error = error.localizedDescription
        }
    }
}
