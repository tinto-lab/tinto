import Foundation
import Observation

@Observable
class AuthTokenStore {
    static let shared = AuthTokenStore()

    var token: String? {
        didSet {
            if let token { UserDefaults.standard.set(token, forKey: "authToken") }
            else { UserDefaults.standard.removeObject(forKey: "authToken") }
        }
    }

    private init() {
        token = UserDefaults.standard.string(forKey: "authToken")
    }
}
