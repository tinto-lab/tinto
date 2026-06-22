import Foundation

struct LoyaltyProgram: Identifiable, Codable {
    let id: UUID
    let cafeId: UUID
    let goalCount: Int
    let active: Bool
    let createdAt: Date

    enum CodingKeys: String, CodingKey {
        case id, goalCount, active, createdAt
        case cafeId = "vendorId"
    }
}
