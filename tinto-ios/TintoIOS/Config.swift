import Foundation

enum Config {
    // Cloud Production URL — used for all device builds (including App Store).
    static let productionBaseURL = "https://tinto-backend-173585933540.europe-west1.run.app"

    // Local Development URL — only used when running in the simulator.
    static let localBaseURL = "http://localhost:8080"

    #if targetEnvironment(simulator)
    static let baseURL = productionBaseURL
    #else
    static let baseURL = productionBaseURL
    #endif
}
