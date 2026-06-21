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

extension Vendor {
    func toCafe() -> Cafe {
        Cafe(
            id: id,
            name: name,
            address: address ?? "",
            country: country ?? "",
            instagramURL: instagramUrl,
            email: email,
            phoneNumber: phoneNumber,
            location: (latitude != nil && longitude != nil)
                ? Cafe.Location(latitude: latitude!, longitude: longitude!)
                : nil,
            hasActiveLoyaltyProgram: false
        )
    }
}
