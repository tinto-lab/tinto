import Foundation
import UIKit

// MARK: - Mock API Client

class MockAPIClient: APIClientProtocol {
    nonisolated let getStub: @Sendable (URL) async throws -> Data
    nonisolated let postStub: @Sendable (URL, Data?) async throws -> Data
    nonisolated let patchStub: @Sendable (URL, Data) async throws -> Data
    nonisolated let deleteStub: @Sendable (URL) async throws -> Data
    nonisolated let postMultipartStub: @Sendable (URL, String, Data, String, String) async throws -> Data
    nonisolated let patchMultipartStub: @Sendable (URL, String, Data, String, String) async throws -> Data

    init(
        getStub: @escaping @Sendable (URL) async throws -> Data = { _ in Data() },
        postStub: @escaping @Sendable (URL, Data?) async throws -> Data = { _, _ in Data() },
        patchStub: @escaping @Sendable (URL, Data) async throws -> Data = { _, _ in Data() },
        deleteStub: @escaping @Sendable (URL) async throws -> Data = { _ in Data() },
        postMultipartStub: @escaping @Sendable (URL, String, Data, String, String) async throws -> Data = { _, _, _, _, _ in Data() },
        patchMultipartStub: @escaping @Sendable (URL, String, Data, String, String) async throws -> Data = { _, _, _, _, _ in Data() }
    ) {
        self.getStub = getStub
        self.postStub = postStub
        self.patchStub = patchStub
        self.deleteStub = deleteStub
        self.postMultipartStub = postMultipartStub
        self.patchMultipartStub = patchMultipartStub
    }

    nonisolated func get(_ url: URL) async throws -> Data {
        try await getStub(url)
    }

    nonisolated func post(_ url: URL, json: Data?) async throws -> Data {
        try await postStub(url, json)
    }

    nonisolated func patch(_ url: URL, json: Data) async throws -> Data {
        try await patchStub(url, json)
    }

    nonisolated func delete(_ url: URL) async throws -> Data {
        try await deleteStub(url)
    }

    nonisolated func postMultipart(_ url: URL, fieldName: String, data: Data, mimeType: String, fileName: String) async throws -> Data {
        try await postMultipartStub(url, fieldName, data, mimeType, fileName)
    }

    nonisolated func patchMultipart(_ url: URL, fieldName: String, data: Data, mimeType: String, fileName: String) async throws -> Data {
        try await patchMultipartStub(url, fieldName, data, mimeType, fileName)
    }
}

// MARK: - Mock Authentication Service

class MockAuthenticationService: AuthenticationServiceProtocol {
    var signInResult: AuthenticationService.SignInResult?
    var signInError: Error?
    
    init(signInResult: AuthenticationService.SignInResult? = nil, signInError: Error? = nil) {
        self.signInResult = signInResult
        self.signInError = signInError
    }

    func signInWithGoogle() async throws -> AuthenticationService.SignInResult {
        if let error = signInError {
            throw error
        }
        if let result = signInResult {
            return result
        }

        // Return a default mock user
        let user = User(
            id: UUID(),
            email: "jane.doe@example.com",
            name: "Jane",
            roles: [.business]
        )
        return AuthenticationService.SignInResult(user: user, isNewUser: false)
    }

    func signInWithApple() async throws -> AuthenticationService.SignInResult {
        if let error = signInError {
            throw error
        }
        if let result = signInResult {
            return result
        }

        let user = User(
            id: UUID(),
            email: "jane.doe.apple@example.com",
            name: "Jane",
            roles: [.business]
        )
        return AuthenticationService.SignInResult(user: user, isNewUser: false)
    }

    func signInWithAppleToken(idToken: String) async throws -> AuthenticationService.SignInResult {
        if let error = signInError {
            throw error
        }
        if let result = signInResult {
            return result
        }

        let user = User(
            id: UUID(),
            email: "jane.doe.apple@example.com",
            name: "Jane",
            roles: [.business]
        )
        return AuthenticationService.SignInResult(user: user, isNewUser: false)
    }

    func register(email: String, password: String, name: String?) async throws -> AuthenticationService.SignInResult {
        if let error = signInError {
            throw error
        }
        if let result = signInResult {
            return result
        }

        let user = User(
            id: UUID(),
            email: email,
            name: name,
            roles: []
        )
        return AuthenticationService.SignInResult(user: user, isNewUser: true)
    }

    func loginWithEmail(email: String, password: String) async throws -> AuthenticationService.SignInResult {
        if let error = signInError {
            throw error
        }
        if let result = signInResult {
            return result
        }

        let user = User(
            id: UUID(),
            email: email,
            name: "Jane",
            roles: []
        )
        return AuthenticationService.SignInResult(user: user, isNewUser: false)
    }

    func signOut() {
        // No-op for mocks
    }

    func performAppleSignInForRevocation() async throws -> (idToken: String, authorizationCode: String?) {
        return (idToken: "mock-id-token", authorizationCode: "mock-auth-code")
    }

    func deleteAccount(userId: UUID, appleCode: String?) async throws {
        // No-op for mocks
    }

    func disconnectGoogle() async throws {
        // No-op for mocks
    }
}

// MARK: - Preview Mock Data Generators

struct PreviewMocks {
    nonisolated static let sampleCafeId = UUID(uuidString: "e751280d-83b3-469b-986c-0d3a776c5f73")!

    nonisolated static var sampleCafe: Cafe {
        Cafe(
            id: sampleCafeId,
            name: "The Daily Grind",
            address: "123 Main Street, Downtown",
            country: "United States",
            instagramURL: "https://instagram.com/dailygrind",
            email: "hello@dailygrind.com",
            phoneNumber: "+1 234 567 8900",
            location: Cafe.Location(latitude: 37.7749, longitude: -122.4194),
            hasActiveLoyaltyProgram: true,
            staticQrEnabled: false
        )
    }

    nonisolated static var sampleCards: [LoyaltyCard] {
        [
            LoyaltyCard(
                id: UUID(),
                cafeId: sampleCafeId,
                programId: UUID(),
                goalCount: 5,
                stampCount: 3,
                status: .active,
                programStartedAt: Calendar.current.date(byAdding: .month, value: -1, to: .now)!
            )
        ]
    }

    nonisolated static var sampleReviews: [Review] {
        [
            Review(
                id: UUID(),
                cafeId: sampleCafeId,
                customerId: UUID(),
                reviewerName: "Alice",
                rating: 5,
                comment: "Best pour-over in the city! Staff is incredibly welcoming.",
                createdAt: Calendar.current.date(byAdding: .day, value: -2, to: .now)!
            ),
            Review(
                id: UUID(),
                cafeId: sampleCafeId,
                customerId: UUID(),
                reviewerName: "Bob",
                rating: 4,
                comment: "Great workspace setup and fast Wi-Fi. Coffee is solid.",
                createdAt: Calendar.current.date(byAdding: .day, value: -7, to: .now)!
            )
        ]
    }

    nonisolated static var sampleReviewSummary: ReviewSummary {
        ReviewSummary(averageRating: 4.5, totalCount: 2)
    }

    nonisolated static var samplePhotos: [CafePhoto] {
        [
            CafePhoto(
                id: UUID(),
                cafeId: sampleCafeId,
                url: "https://example.com/photo1.jpg",
                contentType: "image/jpeg",
                fileSize: 1024,
                createdAt: Date()
            )
        ]
    }

    nonisolated static var samplePrograms: [LoyaltyProgram] {
        [
            LoyaltyProgram(
                id: UUID(),
                cafeId: sampleCafeId,
                goalCount: 5,
                active: true,
                createdAt: Calendar.current.date(byAdding: .month, value: -2, to: .now)!,
                staticQrCooldownHours: 0
            )
        ]
    }
    
    nonisolated static var sampleStats: ProgramStats {
        ProgramStats(activeCount: 15, redeemableCount: 3, redeemedCount: 12)
    }
}
