import CoreImage
import CoreImage.CIFilterBuiltins
import Observation
import SwiftUI

@Observable
@MainActor
class QRCodeViewModel {
    var vendors: [Vendor] = []
    var selectedVendor: Vendor? {
        didSet {
            guard let vendor = selectedVendor else { return }
            refreshTimer?.invalidate()
            Task { await fetchQRToken(for: vendor) }
            Task { await loadLoyaltyProgram(for: vendor) }
        }
    }
    var qrImage: UIImage?
    var error: String?
    var loyaltyProgram: LoyaltyProgram?
    var programError: String?

    private var refreshTimer: Timer?
    private let decoder: JSONDecoder = {
        let d = JSONDecoder()
        d.keyDecodingStrategy = .convertFromSnakeCase
        return d
    }()

    func loadVendors() async {
        error = nil

        guard let url = URL(string: "\(Config.baseURL)/vendors/mine") else {
            error = "Invalid URL"
            return
        }
        do {
            var request = URLRequest(url: url)
            if let token = AuthTokenStore.shared.token {
                request.setValue("Bearer \(token)", forHTTPHeaderField: "Authorization")
            }
            let (data, _) = try await URLSession.shared.data(for: request)
            vendors = try JSONDecoder().decode([Vendor].self, from: data)
            if selectedVendor == nil {
                selectedVendor = vendors.first
            }
        } catch {
            self.error = error.localizedDescription
        }
    }

    func fetchQRToken(for vendor: Vendor) async {
        error = nil

        guard let url = URL(string: "\(Config.baseURL)/vendors/\(vendor.id)/qr-token") else {
            error = "Invalid URL"
            return
        }
        do {
            var request = URLRequest(url: url)
            if let token = AuthTokenStore.shared.token {
                request.setValue("Bearer \(token)", forHTTPHeaderField: "Authorization")
            }
            let (data, _) = try await URLSession.shared.data(for: request)
            let response = try JSONDecoder().decode(QRTokenResponse.self, from: data)
            qrImage = makeQRImage(from: response.token)
            scheduleRefresh(for: vendor)
        } catch {
            self.error = error.localizedDescription
        }
    }

    func refresh() async {
        guard let vendor = selectedVendor else { return }
        await fetchQRToken(for: vendor)
    }

    func loadLoyaltyProgram(for vendor: Vendor) async {
        programError = nil
        guard let url = URL(string: "\(Config.baseURL)/loyalty/programs/\(vendor.id)") else { return }
        do {
            let (data, response) = try await URLSession.shared.data(from: url)
            if (response as? HTTPURLResponse)?.statusCode == 404 {
                loyaltyProgram = nil
                return
            }
            loyaltyProgram = try decoder.decode(LoyaltyProgram.self, from: data)
        } catch {
            programError = error.localizedDescription
        }
    }

    func createLoyaltyProgram(goalCount: Int) async {
        guard let vendor = selectedVendor,
              let token = AuthTokenStore.shared.token,
              let url = URL(string: "\(Config.baseURL)/loyalty/programs")
        else { return }

        var request = URLRequest(url: url)
        request.httpMethod = "POST"
        request.setValue("application/json", forHTTPHeaderField: "Content-Type")
        request.setValue("Bearer \(token)", forHTTPHeaderField: "Authorization")
        struct Body: Encodable { let vendorId: String; let goalCount: Int }
        request.httpBody = try? JSONEncoder().encode(Body(vendorId: vendor.id.uuidString, goalCount: goalCount))

        do {
            let (data, response) = try await URLSession.shared.data(for: request)
            if (response as? HTTPURLResponse)?.statusCode == 200 {
                loyaltyProgram = try decoder.decode(LoyaltyProgram.self, from: data)
            }
        } catch {
            programError = error.localizedDescription
        }
    }

    private func scheduleRefresh(for vendor: Vendor) {
        refreshTimer?.invalidate()
        refreshTimer = Timer.scheduledTimer(withTimeInterval: 9 * 60, repeats: false) { [weak self] _ in
            Task { @MainActor [weak self] in
                await self?.fetchQRToken(for: vendor)
            }
        }
    }

    private func makeQRImage(from string: String) -> UIImage? {
        let filter = CIFilter.qrCodeGenerator()
        filter.message = Data(string.utf8)
        filter.correctionLevel = "M"
        guard let output = filter.outputImage else { return nil }
        let scaled = output.transformed(by: CGAffineTransform(scaleX: 10, y: 10))
        let context = CIContext()
        guard let cgImage = context.createCGImage(scaled, from: scaled.extent) else { return nil }
        return UIImage(cgImage: cgImage)
    }
}

private struct QRTokenResponse: Decodable {
    let token: String
}
