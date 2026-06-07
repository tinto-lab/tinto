import Foundation

struct VendorPhoto: Identifiable, Codable {
    let id: UUID
    let vendorId: UUID
    let url: String
    let contentType: String
    let fileSize: Int
    let createdAt: Date
}
