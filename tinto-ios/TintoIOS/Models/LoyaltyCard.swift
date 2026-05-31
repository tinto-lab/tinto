import Foundation

struct LoyaltyCard: Identifiable, Codable {
    let id: UUID
    let vendorId: UUID
    let programId: UUID
    let goalCount: Int
    let stampCount: Int
    let status: Status
    let programStartedAt: Date

    enum Status: String, Codable {
        case active, redeemable, redeemed
    }
}
