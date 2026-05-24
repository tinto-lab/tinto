import Foundation

enum Config {
    #if targetEnvironment(simulator)
    static let baseURL = "http://localhost:8080"
    #else
    static let baseURL = "http://192.168.1.172:8080"
    #endif
}
