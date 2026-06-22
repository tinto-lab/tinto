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

    var cafes: [Cafe] = []
    var selectedCafe: Cafe? {
        didSet {
            guard let cafe = selectedCafe else { return }
            refreshTimer?.invalidate()
            Task { await fetchQRToken(for: cafe) }
        }
    }
    var qrImage: UIImage?
    var error: String?

    private var refreshTimer: Timer?

    func loadCafes() async {
        error = nil
        guard let url = URL(string: "\(Config.baseURL)/vendors/mine") else { return }
        do {
            let data = try await apiClient.get(url)
            cafes = try JSONDecoder().decode([Cafe].self, from: data)
            if selectedCafe == nil { selectedCafe = cafes.first }
        } catch {
            self.error = error.localizedDescription
        }
    }

    func fetchQRToken(for cafe: Cafe) async {
        error = nil
        guard let url = URL(string: "\(Config.baseURL)/vendors/\(cafe.id)/qr-token") else { return }
        do {
            let data = try await apiClient.get(url)
            let response = try JSONDecoder().decode(QRTokenResponse.self, from: data)
            qrImage = makeQRImage(from: response.token)
            scheduleRefresh(for: cafe)
        } catch {
            self.error = error.localizedDescription
        }
    }

    func refresh() async {
        guard let cafe = selectedCafe else { return }
        await fetchQRToken(for: cafe)
    }

    private func scheduleRefresh(for cafe: Cafe) {
        refreshTimer?.invalidate()
        refreshTimer = Timer.scheduledTimer(withTimeInterval: 9 * 60, repeats: false) { [weak self] _ in
            Task { @MainActor [weak self] in await self?.fetchQRToken(for: cafe) }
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
