import Foundation

struct APIClient {
    static let shared = APIClient()

    struct APIError: LocalizedError {
        let statusCode: Int
        let message: String
        var errorDescription: String? { message }
    }

    func get(_ url: URL) async throws -> Data {
        try await execute(URLRequest(url: url))
    }

    func post(_ url: URL, json: Data? = nil) async throws -> Data {
        var request = URLRequest(url: url)
        request.httpMethod = "POST"
        if let json {
            request.setValue("application/json", forHTTPHeaderField: "Content-Type")
            request.httpBody = json
        }
        return try await execute(request)
    }

    func patch(_ url: URL, json: Data) async throws -> Data {
        var request = URLRequest(url: url)
        request.httpMethod = "PATCH"
        request.setValue("application/json", forHTTPHeaderField: "Content-Type")
        request.httpBody = json
        return try await execute(request)
    }

    private func execute(_ request: URLRequest) async throws -> Data {
        var req = request
        if let token = AuthTokenStore.shared.token {
            req.setValue("Bearer \(token)", forHTTPHeaderField: "Authorization")
        }
        let (data, response) = try await URLSession.shared.data(for: req)
        if let http = response as? HTTPURLResponse, !(200..<300).contains(http.statusCode) {
            let message = (try? JSONDecoder().decode([String: String].self, from: data))?["message"]
                ?? HTTPURLResponse.localizedString(forStatusCode: http.statusCode)
            throw APIError(statusCode: http.statusCode, message: message)
        }
        return data
    }
}

extension JSONDecoder {
    // Standard decoder for backend responses that use snake_case keys and ISO 8601 dates.
    static let api: JSONDecoder = {
        let d = JSONDecoder()
        d.keyDecodingStrategy = .convertFromSnakeCase
        d.dateDecodingStrategy = .custom { decoder in
            let s = try decoder.singleValueContainer().decode(String.self)
            let f = ISO8601DateFormatter()
            f.formatOptions = [.withInternetDateTime, .withFractionalSeconds]
            if let date = f.date(from: s) { return date }
            f.formatOptions = [.withInternetDateTime]
            if let date = f.date(from: s) { return date }
            throw DecodingError.dataCorruptedError(
                in: try decoder.singleValueContainer(),
                debugDescription: "Invalid ISO 8601 date: \(s)"
            )
        }
        return d
    }()
}
