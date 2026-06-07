import Foundation
import Observation

@Observable
@MainActor
class ReviewViewModel {
    private let apiClient: APIClientProtocol

    init(apiClient: APIClientProtocol = APIClient.shared) {
        self.apiClient = apiClient
    }

    var reviews: [Review] = []
    var summary: ReviewSummary?
    var isLoading = false
    var isSubmitting = false
    var error: String?

    func fetchSummary(vendorId: UUID) async {
        guard let url = URL(string: "\(Config.baseURL)/vendors/\(vendorId.uuidString)/reviews/summary") else { return }
        do {
            let data = try await apiClient.get(url)
            summary = try JSONDecoder.api.decode(ReviewSummary.self, from: data)
        } catch {
            // non-fatal: summary chip just won't show
        }
    }

    func fetchReviews(vendorId: UUID) async {
        isLoading = true
        error = nil
        defer { isLoading = false }
        guard let url = URL(string: "\(Config.baseURL)/vendors/\(vendorId.uuidString)/reviews") else { return }
        do {
            let data = try await apiClient.get(url)
            reviews = try JSONDecoder.api.decode([Review].self, from: data)
        } catch {
            self.error = error.localizedDescription
        }
    }

    func submitReview(vendorId: UUID, rating: Int, comment: String?) async -> Bool {
        guard let url = URL(string: "\(Config.baseURL)/vendors/\(vendorId.uuidString)/reviews") else { return false }
        isSubmitting = true
        defer { isSubmitting = false }
        struct Body: Encodable { let rating: Int; let comment: String? }
        guard let json = try? JSONEncoder().encode(Body(rating: rating, comment: comment)) else { return false }
        do {
            _ = try await apiClient.post(url, json: json)
            await fetchReviews(vendorId: vendorId)
            await fetchSummary(vendorId: vendorId)
            return true
        } catch {
            self.error = error.localizedDescription
            return false
        }
    }
}
