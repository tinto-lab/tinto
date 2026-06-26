import Foundation

struct User: Codable {
    let id: UUID
    let email: String
    let name: String?
    let roles: [Role]

    /// An elevated role a user can be granted. Customer is the implicit
    /// baseline for every account, so it is not represented here.
    enum Role: String, Codable {
        case business = "BUSINESS"
    }

    var isBusiness: Bool { roles.contains(.business) }

    enum CodingKeys: String, CodingKey {
        case id, email, name, roles
    }
}

/// The mode a user is currently operating in. Everyone can use Tinto as a
/// customer; business mode requires the BUSINESS role.
enum UserMode: String, Codable {
    case customer = "CUSTOMER"
    case business = "BUSINESS"

    var displayName: String {
        switch self {
        case .customer: return "Customer"
        case .business: return "Business Owner"
        }
    }
}
