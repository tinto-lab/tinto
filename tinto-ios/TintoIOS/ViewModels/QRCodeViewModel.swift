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
        }
    }
    var qrImage: UIImage?
    var isLoading = false
    var error: String?

    private var refreshTimer: Timer?

    func loadVendors() async {
        isLoading = true
        error = nil
        defer { isLoading = false }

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
        isLoading = true
        error = nil
        qrImage = nil
        defer { isLoading = false }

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

    func refresh() {
        guard let vendor = selectedVendor else { return }
        Task { await fetchQRToken(for: vendor) }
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
