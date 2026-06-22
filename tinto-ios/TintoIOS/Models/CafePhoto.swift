import Foundation

struct CafePhoto: Identifiable, Codable {
    let id: UUID
    let cafeId: UUID
    let url: String
    let contentType: String
    let fileSize: Int
    let createdAt: Date

    enum CodingKeys: String, CodingKey {
        case id, url, contentType, fileSize, createdAt
        case cafeId = "vendorId"
    }
}
