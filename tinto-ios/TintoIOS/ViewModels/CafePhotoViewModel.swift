import Foundation
import Observation

@Observable
class CafePhotoViewModel {
    private let cafeId: UUID
    var photos: [CafePhoto] = []
    var isLoading = false
    var error: String?

    private let apiClient: APIClientProtocol

    init(cafeId: UUID, apiClient: APIClientProtocol = APIClient.shared) {
        self.cafeId = cafeId
        self.apiClient = apiClient
    }

    func load() async {
        isLoading = true
        defer { isLoading = false }
        do {
            let url = URL(string: "\(Config.baseURL)/vendors/\(cafeId)/photos")!
            let data = try await apiClient.get(url)
            photos = try JSONDecoder.api.decode([CafePhoto].self, from: data)
        } catch {
            self.error = error.localizedDescription
        }
    }

    func upload(imageData: Data, mimeType: String) async {
        do {
            let url = URL(string: "\(Config.baseURL)/vendors/\(cafeId)/photos")!
            let data = try await apiClient.postMultipart(url, fieldName: "photo", data: imageData, mimeType: mimeType, fileName: "photo.jpg")
            let photo = try JSONDecoder.api.decode(CafePhoto.self, from: data)
            photos.append(photo)
        } catch {
            self.error = error.localizedDescription
        }
    }

    func replace(photoId: UUID, imageData: Data, mimeType: String) async {
        do {
            let url = URL(string: "\(Config.baseURL)/vendors/\(cafeId)/photos/\(photoId)")!
            let data = try await apiClient.patchMultipart(url, fieldName: "photo", data: imageData, mimeType: mimeType, fileName: "photo.jpg")
            let updated = try JSONDecoder.api.decode(CafePhoto.self, from: data)
            if let idx = photos.firstIndex(where: { $0.id == photoId }) {
                photos[idx] = updated
            }
        } catch {
            self.error = error.localizedDescription
        }
    }

    func delete(photoId: UUID) async {
        do {
            let url = URL(string: "\(Config.baseURL)/vendors/\(cafeId)/photos/\(photoId)")!
            _ = try await apiClient.delete(url)
            photos.removeAll { $0.id == photoId }
        } catch {
            self.error = error.localizedDescription
        }
    }
}
