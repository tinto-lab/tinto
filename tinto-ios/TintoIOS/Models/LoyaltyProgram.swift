import Foundation

struct LoyaltyProgram: Codable {
    let id: UUID
    let vendorId: UUID
    let goalCount: Int
    let active: Bool
}
