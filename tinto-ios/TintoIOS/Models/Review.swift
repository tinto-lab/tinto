import Foundation

struct Review: Identifiable, Codable {
    let id: UUID
    let cafeId: UUID
    let customerId: UUID
    let rating: Int
    let comment: String?
    let createdAt: Date

    enum CodingKeys: String, CodingKey {
        case id, customerId, rating, comment, createdAt
        case cafeId = "vendorId"
    }
}

struct ReviewSummary: Codable {
    let averageRating: Double
    let totalCount: Int
}
