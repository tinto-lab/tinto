import Foundation

protocol APIClientProtocol {
    func get(_ url: URL) async throws -> Data
    func post(_ url: URL, json: Data?) async throws -> Data
    func patch(_ url: URL, json: Data) async throws -> Data
    func delete(_ url: URL) async throws -> Data
    func postMultipart(_ url: URL, fieldName: String, data: Data, mimeType: String, fileName: String) async throws -> Data
    func patchMultipart(_ url: URL, fieldName: String, data: Data, mimeType: String, fileName: String) async throws -> Data
}

extension APIClientProtocol {
    func post(_ url: URL, json: Data? = nil) async throws -> Data {
        try await post(url, json: json)
    }
}

struct APIClient: APIClientProtocol {
    nonisolated static let shared: APIClientProtocol = APIClient()

    struct APIError: LocalizedError {
        let statusCode: Int
        let message: String
        var errorDescription: String? { message }
    }

    nonisolated func get(_ url: URL) async throws -> Data {
        try await execute(URLRequest(url: url))
    }

    nonisolated func post(_ url: URL, json: Data? = nil) async throws -> Data {
        var request = URLRequest(url: url)
        request.httpMethod = "POST"
        if let json {
            request.setValue("application/json", forHTTPHeaderField: "Content-Type")
            request.httpBody = json
        }
        return try await execute(request)
    }

    nonisolated func patch(_ url: URL, json: Data) async throws -> Data {
        var request = URLRequest(url: url)
        request.httpMethod = "PATCH"
        request.setValue("application/json", forHTTPHeaderField: "Content-Type")
        request.httpBody = json
        return try await execute(request)
    }

    nonisolated func delete(_ url: URL) async throws -> Data {
        var request = URLRequest(url: url)
        request.httpMethod = "DELETE"
        return try await execute(request)
    }

    nonisolated func postMultipart(_ url: URL, fieldName: String, data: Data, mimeType: String, fileName: String) async throws -> Data {
        try await executeMultipart(url, method: "POST", fieldName: fieldName, data: data, mimeType: mimeType, fileName: fileName)
    }

    nonisolated func patchMultipart(_ url: URL, fieldName: String, data: Data, mimeType: String, fileName: String) async throws -> Data {
        try await executeMultipart(url, method: "PATCH", fieldName: fieldName, data: data, mimeType: mimeType, fileName: fileName)
    }

    nonisolated private func executeMultipart(_ url: URL, method: String, fieldName: String, data: Data, mimeType: String, fileName: String) async throws -> Data {
        let boundary = UUID().uuidString
        var request = URLRequest(url: url)
        request.httpMethod = method
        request.setValue("multipart/form-data; boundary=\(boundary)", forHTTPHeaderField: "Content-Type")
        var body = Data()
        body.append("--\(boundary)\r\n".data(using: .utf8)!)
        body.append("Content-Disposition: form-data; name=\"\(fieldName)\"; filename=\"\(fileName)\"\r\n".data(using: .utf8)!)
        body.append("Content-Type: \(mimeType)\r\n\r\n".data(using: .utf8)!)
        body.append(data)
        body.append("\r\n--\(boundary)--\r\n".data(using: .utf8)!)
        request.httpBody = body
        return try await execute(request)
    }

    nonisolated private func execute(_ request: URLRequest) async throws -> Data {
        var req = request
        let token = await AuthTokenStore.shared.token
        if let token {
            req.setValue("Bearer \(token)", forHTTPHeaderField: "Authorization")
        }
        let (data, response) = try await URLSession.shared.data(for: req)
        if let http = response as? HTTPURLResponse, !(200..<300).contains(http.statusCode) {
            // A 401 on a request that carried a token means the token is expired or
            // revoked — clear it so the app falls back to the signed-out state.
            if http.statusCode == 401, token != nil {
                await MainActor.run { AuthTokenStore.shared.token = nil }
                throw APIError(statusCode: 401, message: "Your session has expired. Please sign in again.")
            }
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

extension JSONEncoder {
    static let api: JSONEncoder = {
        let e = JSONEncoder()
        e.keyEncodingStrategy = .convertToSnakeCase
        let f = ISO8601DateFormatter()
        f.formatOptions = [.withInternetDateTime, .withFractionalSeconds]
        e.dateEncodingStrategy = .custom { date, encoder in
            var container = encoder.singleValueContainer()
            try container.encode(f.string(from: date))
        }
        return e
    }()
}
