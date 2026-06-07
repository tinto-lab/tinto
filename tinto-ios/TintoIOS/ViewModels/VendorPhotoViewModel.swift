import Foundation
import Observation

@Observable
class VendorPhotoViewModel {
    private let vendorId: UUID
    var photos: [VendorPhoto] = []
    var isLoading = false
    var error: String?

    private let apiClient: APIClientProtocol

    init(vendorId: UUID, apiClient: APIClientProtocol = APIClient.shared) {
        self.vendorId = vendorId
        self.apiClient = apiClient
    }

    func load() async {
        isLoading = true
        defer { isLoading = false }
        do {
            let url = URL(string: "\(Config.baseURL)/vendors/\(vendorId)/photos")!
            let data = try await apiClient.get(url)
            photos = try JSONDecoder.api.decode([VendorPhoto].self, from: data)
        } catch {
            self.error = error.localizedDescription
        }
    }

    func upload(imageData: Data, mimeType: String) async {
        do {
            let url = URL(string: "\(Config.baseURL)/vendors/\(vendorId)/photos")!
            let data = try await apiClient.postMultipart(url, fieldName: "photo", data: imageData, mimeType: mimeType, fileName: "photo.jpg")
            let photo = try JSONDecoder.api.decode(VendorPhoto.self, from: data)
            photos.append(photo)
        } catch {
            self.error = error.localizedDescription
        }
    }

    func replace(photoId: UUID, imageData: Data, mimeType: String) async {
        do {
            let url = URL(string: "\(Config.baseURL)/vendors/\(vendorId)/photos/\(photoId)")!
            let data = try await apiClient.patchMultipart(url, fieldName: "photo", data: imageData, mimeType: mimeType, fileName: "photo.jpg")
            let updated = try JSONDecoder.api.decode(VendorPhoto.self, from: data)
            if let idx = photos.firstIndex(where: { $0.id == photoId }) {
                photos[idx] = updated
            }
        } catch {
            self.error = error.localizedDescription
        }
    }

    func delete(photoId: UUID) async {
        do {
            let url = URL(string: "\(Config.baseURL)/vendors/\(vendorId)/photos/\(photoId)")!
            _ = try await apiClient.delete(url)
            photos.removeAll { $0.id == photoId }
        } catch {
            self.error = error.localizedDescription
        }
    }
}
