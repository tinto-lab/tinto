import Foundation

struct User: Codable {
    let id: UUID
    let name: String
    let email: String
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
        case id, name, email
        case userTypes = "userTypes"
    }
}
