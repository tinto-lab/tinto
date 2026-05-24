import Foundation

struct User: Codable {
    let id: UUID
    let name: String
    let email: String
    let userType: UserType

    enum UserType: String, Codable {
        case business
        case customer
    }

    enum CodingKeys: String, CodingKey {
        case id, name, email
        case userType = "user_type"
    }
}
