import Foundation

class AuthTokenStore {
    static let shared = AuthTokenStore()
    private init() {}

    private let key = "authToken"

    var token: String? {
        get { UserDefaults.standard.string(forKey: key) }
        set {
            if let t = newValue {
                UserDefaults.standard.set(t, forKey: key)
            } else {
                UserDefaults.standard.removeObject(forKey: key)
            }
        }
    }
}
