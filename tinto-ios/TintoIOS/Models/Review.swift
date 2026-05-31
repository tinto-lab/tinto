import Foundation

struct Review: Identifiable, Codable {
    let id: UUID
    let vendorId: UUID
    let customerId: UUID
    let reviewerName: String
    let rating: Int
    let comment: String?
    let createdAt: Date
}

struct ReviewSummary: Codable {
    let averageRating: Double
    let totalCount: Int
}
