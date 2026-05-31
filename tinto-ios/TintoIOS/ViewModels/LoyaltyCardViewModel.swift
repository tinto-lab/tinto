import Foundation
import Observation

@Observable
@MainActor
class LoyaltyCardViewModel {
    var cards: [LoyaltyCard] = []
    var isLoading = false
    var error: String?

    private let decoder: JSONDecoder = {
        let d = JSONDecoder()
        d.keyDecodingStrategy = .convertFromSnakeCase
        d.dateDecodingStrategy = .custom { decoder in
            let s = try decoder.singleValueContainer().decode(String.self)
            let formatter = ISO8601DateFormatter()
            formatter.formatOptions = [.withInternetDateTime, .withFractionalSeconds]
            if let date = formatter.date(from: s) { return date }
            throw DecodingError.dataCorruptedError(
                in: try decoder.singleValueContainer(),
                debugDescription: "Invalid ISO 8601 date: \(s)"
            )
        }
        return d
    }()

    func load(vendorId: UUID, statuses: [String]? = nil) async {
        isLoading = true
        error = nil
        defer { isLoading = false }

        guard let token = AuthTokenStore.shared.token else { return }

        var components = URLComponents(string: "\(Config.baseURL)/loyalty/cards/mine")
        var queryItems = [URLQueryItem(name: "vendorId", value: vendorId.uuidString)]
        statuses?.forEach { queryItems.append(URLQueryItem(name: "status", value: $0)) }
        components?.queryItems = queryItems
        guard let url = components?.url else { return }

        do {
            var request = URLRequest(url: url)
            request.setValue("Bearer \(token)", forHTTPHeaderField: "Authorization")
            let (data, _) = try await URLSession.shared.data(for: request)
            cards = try decoder.decode([LoyaltyCard].self, from: data)
        } catch {
            self.error = error.localizedDescription
        }
    }

    func redeem(cardId: UUID, vendorId: UUID) async {
        guard let token = AuthTokenStore.shared.token,
              let url = URL(string: "\(Config.baseURL)/loyalty/cards/\(cardId.uuidString)/redeem")
        else { return }

        var request = URLRequest(url: url)
        request.httpMethod = "POST"
        request.setValue("Bearer \(token)", forHTTPHeaderField: "Authorization")

        do {
            let (_, response) = try await URLSession.shared.data(for: request)
            if (response as? HTTPURLResponse)?.statusCode == 200 {
                await load(vendorId: vendorId)
            }
        } catch {
            self.error = error.localizedDescription
        }
    }
}
