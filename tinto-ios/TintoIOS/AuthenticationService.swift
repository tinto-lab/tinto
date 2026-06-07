import Foundation
import GoogleSignIn

protocol AuthenticationServiceProtocol {
    func signInWithGoogle() async throws -> AuthenticationService.SignInResult
    func signOut()
}

class AuthenticationService: AuthenticationServiceProtocol {

    // MARK: - Google Sign In

    struct SignInResult {
        let user: User
        let isNewUser: Bool
    }

    func signInWithGoogle() async throws -> SignInResult {
        guard let windowScene = UIApplication.shared.connectedScenes.first as? UIWindowScene,
              let rootViewController = windowScene.windows.first?.rootViewController else {
            throw AuthenticationError.failed("No root view controller")
        }

        let result = try await GIDSignIn.sharedInstance.signIn(withPresenting: rootViewController)

        guard let idToken = result.user.idToken?.tokenString else {
            throw AuthenticationError.failed("No ID token from Google")
        }

        let authResponse = try await backendLogin(provider: "google", idToken: idToken)
        AuthTokenStore.shared.token = authResponse.token

        let user = User(
            id: UUID(uuidString: authResponse.userId) ?? UUID(),
            name: result.user.profile?.name ?? "Google User",
            email: authResponse.email,
            userTypes: authResponse.userTypes
        )
        return SignInResult(user: user, isNewUser: authResponse.isNewUser)
    }

    // MARK: - Sign Out

    func signOut() {
        GIDSignIn.sharedInstance.signOut()
        AuthTokenStore.shared.token = nil
    }

    // MARK: - Private

    private struct BackendAuthResponse: Decodable {
        let token: String
        let userId: String
        let email: String
        let userTypes: [User.UserType]
        let isNewUser: Bool
    }

    private func backendLogin(provider: String, idToken: String) async throws -> BackendAuthResponse {
        guard let url = URL(string: "\(Config.baseURL)/auth/login") else {
            throw AuthenticationError.failed("Invalid auth URL")
        }
        var request = URLRequest(url: url)
        request.httpMethod = "POST"
        request.setValue("application/json", forHTTPHeaderField: "Content-Type")
        let body: [String: String] = ["provider": provider, "idToken": idToken]
        request.httpBody = try JSONEncoder().encode(body)

        let (data, response) = try await URLSession.shared.data(for: request)
        guard let http = response as? HTTPURLResponse, http.statusCode == 200 else {
            throw AuthenticationError.failed("Backend login failed")
        }
        return try JSONDecoder().decode(BackendAuthResponse.self, from: data)
    }
}

// MARK: - Authentication Errors

enum AuthenticationError: LocalizedError {
    case failed(String)
    case cancelled

    var errorDescription: String? {
        switch self {
        case .failed(let message): return "Authentication failed: \(message)"
        case .cancelled: return "Authentication was cancelled"
        }
    }
}
