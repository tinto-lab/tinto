import Foundation

struct LoyaltyProgram: Identifiable, Codable {
    let id: UUID
    let vendorId: UUID
    let goalCount: Int
    let active: Bool
    let createdAt: Date
}
