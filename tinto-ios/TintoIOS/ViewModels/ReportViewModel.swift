import Foundation
import Observation

@Observable
@MainActor
class ReportViewModel {
    private let apiClient: APIClientProtocol

    init(apiClient: APIClientProtocol = APIClient.shared) {
        self.apiClient = apiClient
    }

    var isSubmitting = false
    var error: String?

    /// Submits a content report. Returns true on success. A single report hides
    /// the content on the backend pending moderation.
    func submit(type: ReportableType, contentId: UUID, reason: ReportReason, details: String?) async -> Bool {
        guard let url = URL(string: "\(Config.baseURL)/reports") else { return false }
        struct Body: Encodable {
            let contentType: String
            let contentId: String
            let reason: String
            let details: String?
        }
        let trimmed = details?.trimmingCharacters(in: .whitespacesAndNewlines)
        let body = Body(
            contentType: type.rawValue,
            contentId: contentId.uuidString,
            reason: reason.rawValue,
            details: (trimmed?.isEmpty ?? true) ? nil : trimmed
        )
        guard let json = try? JSONEncoder().encode(body) else { return false }

        isSubmitting = true
        error = nil
        defer { isSubmitting = false }
        do {
            _ = try await apiClient.post(url, json: json)
            return true
        } catch {
            self.error = error.localizedDescription
            return false
        }
    }
}
