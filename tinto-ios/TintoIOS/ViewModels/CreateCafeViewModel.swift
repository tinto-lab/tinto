import Observation
import Foundation
import CoreLocation

enum LocationStatus {
    case idle
    case requesting
    case granted
    case denied
}

@Observable
@MainActor
class CreateCafeViewModel: NSObject, CLLocationManagerDelegate {
    var name = ""
    var address = ""
    var country = ""
    var email = ""
    var phoneNumber = ""
    var instagramUrl = ""

    var latitude: Double?
    var longitude: Double?
    var locationStatus: LocationStatus = .idle

    var isSaving = false
    var error: String?

    var nameIsValid: Bool { !name.trimmingCharacters(in: .whitespaces).isEmpty }

    private let locationManager = CLLocationManager()
    private let apiClient: APIClientProtocol

    init(apiClient: APIClientProtocol = APIClient.shared) {
        self.apiClient = apiClient
        super.init()
        locationManager.delegate = self
    }

    init(existingCafe: Cafe, apiClient: APIClientProtocol = APIClient.shared) {
        self.apiClient = apiClient
        super.init()
        locationManager.delegate = self
        name = existingCafe.name
        address = existingCafe.address
        country = existingCafe.country
        email = existingCafe.email ?? ""
        phoneNumber = existingCafe.phoneNumber ?? ""
        instagramUrl = existingCafe.instagramURL ?? ""
        latitude = existingCafe.location.latitude
        longitude = existingCafe.location.longitude
        locationStatus = .granted
    }

    func requestLocation() {
        locationStatus = .requesting
        let status = locationManager.authorizationStatus
        if status == .notDetermined {
            locationManager.requestWhenInUseAuthorization()
        } else if status == .authorizedWhenInUse || status == .authorizedAlways {
            locationManager.requestLocation()
        } else {
            locationStatus = .denied
        }
    }

    nonisolated func locationManagerDidChangeAuthorization(_ manager: CLLocationManager) {
        let status = manager.authorizationStatus
        if status == .authorizedWhenInUse || status == .authorizedAlways {
            manager.requestLocation()
        } else if status == .denied || status == .restricted {
            Task { @MainActor [weak self] in self?.locationStatus = .denied }
        }
    }

    nonisolated func locationManager(_ manager: CLLocationManager, didUpdateLocations locations: [CLLocation]) {
        guard let loc = locations.last else { return }
        Task { @MainActor [weak self] in
            self?.latitude = loc.coordinate.latitude
            self?.longitude = loc.coordinate.longitude
            self?.locationStatus = .granted
        }
    }

    nonisolated func locationManager(_ manager: CLLocationManager, didFailWithError error: Error) {
        Task { @MainActor [weak self] in self?.locationStatus = .denied }
    }

    func updateCafe(id: UUID) async -> Cafe? {
        guard let url = URL(string: "\(Config.baseURL)/vendors/\(id)") else { return nil }
        guard let latitude, let longitude else { return nil }
        struct Body: Encodable {
            let name: String
            let address: String
            let country: String
            let latitude: Double
            let longitude: Double
            let email: String?
            let phoneNumber: String?
            let instagramUrl: String?
        }
        let body = Body(
            name: name.trimmingCharacters(in: .whitespaces),
            address: address,
            country: country,
            latitude: latitude,
            longitude: longitude,
            email: email.isEmpty ? nil : email,
            phoneNumber: phoneNumber.isEmpty ? nil : phoneNumber,
            instagramUrl: instagramUrl.isEmpty ? nil : instagramUrl
        )
        guard let json = try? JSONEncoder().encode(body) else { return nil }
        isSaving = true
        error = nil
        defer { isSaving = false }
        do {
            let data = try await apiClient.patch(url, json: json)
            return try JSONDecoder().decode(Cafe.self, from: data)
        } catch {
            self.error = error.localizedDescription
            return nil
        }
    }

    func createCafe() async -> Cafe? {
        guard let url = URL(string: "\(Config.baseURL)/vendors") else { return nil }
        guard let latitude, let longitude else { return nil }
        struct Body: Encodable {
            let name: String
            let address: String
            let country: String
            let latitude: Double
            let longitude: Double
            let email: String?
            let phoneNumber: String?
            let instagramUrl: String?
        }
        let body = Body(
            name: name.trimmingCharacters(in: .whitespaces),
            address: address,
            country: country,
            latitude: latitude,
            longitude: longitude,
            email: email.isEmpty ? nil : email,
            phoneNumber: phoneNumber.isEmpty ? nil : phoneNumber,
            instagramUrl: instagramUrl.isEmpty ? nil : instagramUrl
        )
        guard let json = try? JSONEncoder().encode(body) else { return nil }
        isSaving = true
        error = nil
        defer { isSaving = false }
        do {
            let data = try await apiClient.post(url, json: json)
            return try JSONDecoder().decode(Cafe.self, from: data)
        } catch {
            self.error = error.localizedDescription
            return nil
        }
    }
}
