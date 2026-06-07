import CoreImage
import CoreImage.CIFilterBuiltins
import Observation
import SwiftUI

@Observable
@MainActor
class QRCodeViewModel {
    private let apiClient: APIClientProtocol

    init(apiClient: APIClientProtocol = APIClient.shared) {
        self.apiClient = apiClient
    }

    var vendors: [Vendor] = []
    var selectedVendor: Vendor? {
        didSet {
            guard let vendor = selectedVendor else { return }
            refreshTimer?.invalidate()
            Task { await fetchQRToken(for: vendor) }
        }
    }
    var qrImage: UIImage?
    var error: String?

    private var refreshTimer: Timer?

    func loadVendors() async {
        error = nil
        guard let url = URL(string: "\(Config.baseURL)/vendors/mine") else { return }
        do {
            let data = try await apiClient.get(url)
            vendors = try JSONDecoder().decode([Vendor].self, from: data)
            if selectedVendor == nil { selectedVendor = vendors.first }
        } catch {
            self.error = error.localizedDescription
        }
    }

    func fetchQRToken(for vendor: Vendor) async {
        error = nil
        guard let url = URL(string: "\(Config.baseURL)/vendors/\(vendor.id)/qr-token") else { return }
        do {
            let data = try await apiClient.get(url)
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

    private func scheduleRefresh(for vendor: Vendor) {
        refreshTimer?.invalidate()
        refreshTimer = Timer.scheduledTimer(withTimeInterval: 9 * 60, repeats: false) { [weak self] _ in
            Task { @MainActor [weak self] in await self?.fetchQRToken(for: vendor) }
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
