import Foundation

struct User: Codable {
    let id: UUID
    let email: String
    let name: String?
    let userTypes: [UserType]

    enum UserType: String, Codable {
        case business = "BUSINESS"
        case customer = "CUSTOMER"

        var displayName: String {
            switch self {
            case .customer: return "Customer"
            case .business: return "Business Owner"
            }
        }
    }

    enum CodingKeys: String, CodingKey {
        case id, email, name
        case userTypes = "userTypes"
    }
}
