import Foundation

enum Config {
    #if targetEnvironment(simulator)
    static let baseURL = "http://localhost:8080"
    #else
    static let baseURL = "http://Weis-MacBook-Pro.local:8080"
    #endif
}
