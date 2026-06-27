import Foundation

struct LoyaltyProgram: Identifiable, Codable {
    let id: UUID
    let cafeId: UUID
    let goalCount: Int
    let active: Bool
    let createdAt: Date
    let staticQrCooldownHours: Int

    enum CodingKeys: String, CodingKey {
        case id, goalCount, active, createdAt, staticQrCooldownHours
        case cafeId = "vendorId"
    }
}
