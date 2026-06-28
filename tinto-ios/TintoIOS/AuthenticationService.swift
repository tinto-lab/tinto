import Foundation
import GoogleSignIn
import AuthenticationServices

protocol AuthenticationServiceProtocol {
    func signInWithGoogle() async throws -> AuthenticationService.SignInResult
    func signInWithApple() async throws -> AuthenticationService.SignInResult
    func signInWithAppleToken(idToken: String) async throws -> AuthenticationService.SignInResult
    func register(email: String, password: String, name: String?) async throws -> AuthenticationService.SignInResult
    func loginWithEmail(email: String, password: String) async throws -> AuthenticationService.SignInResult
    func signOut()
    func performAppleSignInForRevocation() async throws -> (idToken: String, authorizationCode: String?)
    func deleteAccount(userId: UUID, appleCode: String?) async throws
    func disconnectGoogle() async throws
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
            email: authResponse.email,
            name: authResponse.name,
            roles: authResponse.roles
        )
        return SignInResult(user: user, isNewUser: authResponse.isNewUser)
    }

    // MARK: - Apple Sign In

    private var appleSignInCoordinator: AppleSignInCoordinator?

    func signInWithApple() async throws -> SignInResult {
        defer {
            self.appleSignInCoordinator = nil
        }
        let (idToken, _) = try await performAppleSignIn()
        return try await signInWithAppleToken(idToken: idToken)
    }

    func signInWithAppleToken(idToken: String) async throws -> SignInResult {
        let authResponse = try await backendLogin(provider: "apple", idToken: idToken)
        AuthTokenStore.shared.token = authResponse.token

        let user = User(
            id: UUID(uuidString: authResponse.userId) ?? UUID(),
            email: authResponse.email,
            name: authResponse.name,
            roles: authResponse.roles
        )
        return SignInResult(user: user, isNewUser: authResponse.isNewUser)
    }

    // MARK: - Email / Password

    func register(email: String, password: String, name: String?) async throws -> SignInResult {
        try await emailAuth(path: "/auth/register", body: ["email": email, "password": password, "name": name])
    }

    func loginWithEmail(email: String, password: String) async throws -> SignInResult {
        try await emailAuth(path: "/auth/login/email", body: ["email": email, "password": password])
    }

    private func emailAuth(path: String, body: [String: String?]) async throws -> SignInResult {
        guard let url = URL(string: "\(Config.baseURL)\(path)") else {
            throw AuthenticationError.failed("Invalid auth URL")
        }
        let json = try JSONEncoder().encode(body)
        let data = try await APIClient.shared.post(url, json: json)
        let authResponse = try JSONDecoder().decode(BackendAuthResponse.self, from: data)
        AuthTokenStore.shared.token = authResponse.token

        let user = User(
            id: UUID(uuidString: authResponse.userId) ?? UUID(),
            email: authResponse.email,
            name: authResponse.name,
            roles: authResponse.roles
        )
        return SignInResult(user: user, isNewUser: authResponse.isNewUser)
    }

    func performAppleSignInForRevocation() async throws -> (idToken: String, authorizationCode: String?) {
        defer {
            self.appleSignInCoordinator = nil
        }
        return try await performAppleSignIn()
    }

    private func performAppleSignIn() async throws -> (idToken: String, authorizationCode: String?) {
        return try await withCheckedThrowingContinuation { continuation in
            let provider = ASAuthorizationAppleIDProvider()
            let request = provider.createRequest()
            request.requestedScopes = [.email]

            let controller = ASAuthorizationController(authorizationRequests: [request])
            let coordinator = AppleSignInCoordinator(continuation: continuation)
            controller.delegate = coordinator
            controller.presentationContextProvider = coordinator

            self.appleSignInCoordinator = coordinator
            controller.performRequests()
        }
    }

    // MARK: - Account Deletion

    func deleteAccount(userId: UUID, appleCode: String?) async throws {
        var urlString = "\(Config.baseURL)/users/\(userId.uuidString)"
        if let appleCode {
            if let encoded = appleCode.addingPercentEncoding(withAllowedCharacters: .urlQueryAllowed) {
                urlString += "?appleCode=\(encoded)"
            }
        }
        guard let url = URL(string: urlString) else {
            throw AuthenticationError.failed("Invalid delete URL")
        }
        _ = try await APIClient.shared.delete(url)
    }

    func disconnectGoogle() async throws {
        try await withCheckedThrowingContinuation { (continuation: CheckedContinuation<Void, Error>) in
            GIDSignIn.sharedInstance.disconnect { error in
                if let error = error {
                    continuation.resume(throwing: error)
                } else {
                    continuation.resume(returning: ())
                }
            }
        }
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
        let name: String?
        let roles: [User.Role]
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
            let message = (try? JSONDecoder().decode([String: String].self, from: data))?["message"]
                ?? "Sign in failed. Please try again."
            throw AuthenticationError.failed(message)
        }
        return try JSONDecoder().decode(BackendAuthResponse.self, from: data)
    }
}

// MARK: - Apple Sign In Coordinator

class AppleSignInCoordinator: NSObject, ASAuthorizationControllerDelegate, ASAuthorizationControllerPresentationContextProviding {
    private let continuation: CheckedContinuation<(idToken: String, authorizationCode: String?), Error>

    init(continuation: CheckedContinuation<(idToken: String, authorizationCode: String?), Error>) {
        self.continuation = continuation
        super.init()
    }

    func presentationAnchor(for controller: ASAuthorizationController) -> ASPresentationAnchor {
        guard let windowScene = UIApplication.shared.connectedScenes.first as? UIWindowScene,
              let window = windowScene.windows.first else {
            fatalError("No window available for Apple Sign In presentation")
        }
        return window
    }

    func authorizationController(controller: ASAuthorizationController, didCompleteWithAuthorization authorization: ASAuthorization) {
        guard let appleIDCredential = authorization.credential as? ASAuthorizationAppleIDCredential else {
            continuation.resume(throwing: AuthenticationError.failed("Invalid credential type"))
            return
        }

        guard let identityTokenData = appleIDCredential.identityToken,
              let identityTokenString = String(data: identityTokenData, encoding: .utf8) else {
            continuation.resume(throwing: AuthenticationError.failed("No identity token returned"))
            return
        }

        var authCodeString: String? = nil
        if let authCodeData = appleIDCredential.authorizationCode {
            authCodeString = String(data: authCodeData, encoding: .utf8)
        }

        continuation.resume(returning: (idToken: identityTokenString, authorizationCode: authCodeString))
    }

    func authorizationController(controller: ASAuthorizationController, didCompleteWithError error: Error) {
        if let error = error as? ASAuthorizationError, error.code == .canceled {
            continuation.resume(throwing: AuthenticationError.cancelled)
        } else {
            continuation.resume(throwing: error)
        }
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
