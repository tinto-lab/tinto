import Foundation
import Observation

@Observable
class AuthTokenStore {
    nonisolated static let shared = AuthTokenStore()

    var token: String? {
        didSet {
            if let token { UserDefaults.standard.set(token, forKey: "authToken") }
            else { UserDefaults.standard.removeObject(forKey: "authToken") }
        }
    }

    // Decoded `exp` claim of the stored JWT; nil when there is no token or it
    // can't be parsed (the 401 handling remains the backstop in that case).
    var tokenExpiresAt: Date? {
        guard let token else { return nil }
        let parts = token.split(separator: ".")
        guard parts.count == 3 else { return nil }
        var b64 = parts[1].replacingOccurrences(of: "-", with: "+")
            .replacingOccurrences(of: "_", with: "/")
        while b64.count % 4 != 0 { b64 += "=" }
        guard let data = Data(base64Encoded: b64),
              let payload = try? JSONSerialization.jsonObject(with: data) as? [String: Any],
              let exp = payload["exp"] as? TimeInterval else { return nil }
        return Date(timeIntervalSince1970: exp)
    }

    nonisolated private init() {
        token = UserDefaults.standard.string(forKey: "authToken")
    }
}
