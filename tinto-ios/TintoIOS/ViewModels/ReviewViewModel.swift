import Foundation
import Observation

@Observable
@MainActor
class ReviewViewModel {
    var reviews: [Review] = []
    var summary: ReviewSummary?
    var isLoading = false
    var isSubmitting = false
    var error: String?

    private let decoder: JSONDecoder = {
        let d = JSONDecoder()
        d.keyDecodingStrategy = .convertFromSnakeCase
        d.dateDecodingStrategy = .iso8601
        return d
    }()

    func fetchSummary(vendorId: UUID) async {
        guard let url = URL(string: "\(Config.baseURL)/vendors/\(vendorId.uuidString)/reviews/summary") else { return }
        do {
            let (data, _) = try await URLSession.shared.data(from: url)
            summary = try decoder.decode(ReviewSummary.self, from: data)
        } catch {
            // non-fatal: chip just won't show
        }
    }

    func fetchReviews(vendorId: UUID) async {
        isLoading = true
        error = nil
        defer { isLoading = false }
        guard let url = URL(string: "\(Config.baseURL)/vendors/\(vendorId.uuidString)/reviews") else { return }
        do {
            let (data, _) = try await URLSession.shared.data(from: url)
            reviews = try decoder.decode([Review].self, from: data)
        } catch {
            self.error = error.localizedDescription
        }
    }

    func submitReview(vendorId: UUID, rating: Int, comment: String?) async -> Bool {
        guard let token = AuthTokenStore.shared.token,
              let url = URL(string: "\(Config.baseURL)/vendors/\(vendorId.uuidString)/reviews")
        else { return false }

        isSubmitting = true
        defer { isSubmitting = false }

        var body: [String: Any] = ["rating": rating]
        if let comment, !comment.isEmpty { body["comment"] = comment }

        var request = URLRequest(url: url)
        request.httpMethod = "POST"
        request.setValue("Bearer \(token)", forHTTPHeaderField: "Authorization")
        request.setValue("application/json", forHTTPHeaderField: "Content-Type")
        request.httpBody = try? JSONSerialization.data(withJSONObject: body)

        do {
            let (_, response) = try await URLSession.shared.data(for: request)
            guard (response as? HTTPURLResponse)?.statusCode == 201 else { return false }
            await fetchReviews(vendorId: vendorId)
            await fetchSummary(vendorId: vendorId)
            return true
        } catch {
            self.error = error.localizedDescription
            return false
        }
    }
}
