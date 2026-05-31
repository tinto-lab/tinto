import Foundation

struct Vendor: Identifiable, Codable, Hashable {
    let id: UUID
    let name: String
    let address: String?
    let country: String?
    let email: String?
    let phoneNumber: String?
    let instagramUrl: String?
    let latitude: Double?
    let longitude: Double?
}
