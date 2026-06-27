//
//  ScanView.swift
//  TintoIOS
//
//  Created by Wei Wang on 07.12.25.
//

import SwiftUI
import Vision
import VisionKit

// MARK: - Scanner wrapper

struct DetectedToken: Identifiable {
    let id = UUID()
    let value: String
}

struct DataScannerRepresentable: UIViewControllerRepresentable {
    @Binding var detectedToken: DetectedToken?
    var isActive: Bool

    func makeUIViewController(context: Context) -> DataScannerViewController {
        let scanner = DataScannerViewController(
            recognizedDataTypes: [.barcode(symbologies: [.qr])],
            qualityLevel: .balanced,
            recognizesMultipleItems: false,
            isHighlightingEnabled: true
        )
        scanner.delegate = context.coordinator
        return scanner
    }

    func updateUIViewController(_ uiViewController: DataScannerViewController, context: Context) {
        if isActive && detectedToken == nil {
            try? uiViewController.startScanning()
        } else {
            uiViewController.stopScanning()
        }
    }

    func makeCoordinator() -> Coordinator {
        Coordinator(detectedToken: $detectedToken)
    }

    class Coordinator: NSObject, DataScannerViewControllerDelegate {
        @Binding var detectedToken: DetectedToken?

        init(detectedToken: Binding<DetectedToken?>) {
            _detectedToken = detectedToken
        }

        func dataScanner(_ dataScanner: DataScannerViewController, didAdd addedItems: [RecognizedItem], allItems: [RecognizedItem]) {
            if let barcode = addedItems.compactMap({ if case .barcode(let b) = $0 { return b } else { return nil } }).first,
               let payload = barcode.payloadStringValue {
                detectedToken = DetectedToken(value: payload)
            }
        }
    }
}

// MARK: - Check-in sheet

struct CheckInSheetView: View {
    let token: DetectedToken
    let cafeName: String
    let onCheckIn: () async throws -> Cafe
    let onComplete: (Cafe?) -> Void

    @State private var isCheckingIn = false
    @State private var checkInSucceeded = false
    @State private var errorMessage: String?

    var body: some View {
        VStack(spacing: 24) {
            if checkInSucceeded {
                Image(systemName: "checkmark.circle.fill")
                    .font(.system(size: 72))
                    .foregroundStyle(Color.claudeInk)
                    .transition(.scale.combined(with: .opacity))

                Text("Checked In!")
                    .font(.title2.bold())
                    .transition(.opacity)
            } else {
                Image(systemName: "checkmark.seal")
                    .font(.system(size: 56))
                    .foregroundStyle(Color.claudeInk)

                VStack(spacing: 8) {
                    Text("Check in at")
                        .font(.subheadline)
                        .foregroundStyle(.secondary)
                    Text(cafeName)
                        .font(.title2.bold())
                        .multilineTextAlignment(.center)
                }

                if let error = errorMessage {
                    Text(error)
                        .font(.footnote)
                        .foregroundStyle(Color.secondary)
                        .multilineTextAlignment(.center)
                        .padding(.horizontal)
                }

                VStack(spacing: 12) {
                    Button {
                        Task {
                            isCheckingIn = true
                            errorMessage = nil
                            do {
                                let cafe = try await onCheckIn()
                                withAnimation(.spring(duration: 0.4)) {
                                    checkInSucceeded = true
                                }
                                try? await Task.sleep(for: .seconds(1.5))
                                onComplete(cafe)
                            } catch {
                                errorMessage = error.localizedDescription
                                isCheckingIn = false
                            }
                        }
                    } label: {
                        Group {
                            if isCheckingIn {
                                ProgressView()
                                    .tint(.white)
                            } else {
                                Text("Check In!")
                                    .fontWeight(.semibold)
                            }
                        }
                        .frame(maxWidth: .infinity)
                        .frame(height: 50)
                    }
                    .buttonStyle(.borderedProminent)
                    .disabled(isCheckingIn)

                    Button("Cancel", role: .cancel) {
                        onComplete(nil)
                    }
                    .foregroundStyle(.secondary)
                }
                .padding(.horizontal)
            }
        }
        .padding(.vertical, 32)
        .presentationDetents([.medium])
        .presentationDragIndicator(.visible)
        .animation(.default, value: checkInSucceeded)
    }
}

// MARK: - Errors

enum CheckInError: LocalizedError {
    case invalidToken
    case invalidSignature
    case staleStaticQr
    case checkInCooldown
    case server(String)
    case failed

    var errorDescription: String? {
        switch self {
        case .invalidToken: return "The QR code does not contain a valid token."
        case .invalidSignature: return "QR code signature is invalid."
        case .staleStaticQr: return "This QR code is no longer valid. Please ask the barista for the current code."
        case .checkInCooldown: return "You've already checked in recently. Please wait before trying again."
        case .server(let message): return message
        case .failed: return "Check-in failed. Please try again."
        }
    }
}

// MARK: - Main view

struct ScanView: View {
    @State private var detectedToken: DetectedToken?
    @State private var isActive = false
    @Environment(AppNavigationState.self) private var navigationState
    private let apiClient: APIClientProtocol

    init(apiClient: APIClientProtocol = APIClient.shared) {
        self.apiClient = apiClient
    }

    var body: some View {
        NavigationStack {
            Group {
                if DataScannerViewController.isSupported {
                    DataScannerRepresentable(detectedToken: $detectedToken, isActive: isActive)
                        .ignoresSafeArea()
                        .onAppear { isActive = true }
                        .onDisappear { isActive = false }
                } else {
                    ContentUnavailableView(
                        "Scanner Not Available",
                        systemImage: "camera.viewfinder",
                        description: Text("QR scanning is not supported on this device.")
                    )
                }
            }
            .navigationTitle("Scan")
            .background(Color.claudeBackground.ignoresSafeArea())
            .sheet(item: $detectedToken) { token in
                CheckInSheetView(
                    token: token,
                    cafeName: decodeCafeName(from: token.value) ?? "this cafe",
                    onCheckIn: {
                        let payload = try verifyAndDecodeJWT(token.value)
                        try await postCheckIn(token: token.value)
                        return try await fetchCafe(cafeId: payload["cafeId"] as? String)
                    },
                    onComplete: { cafe in
                        if let cafe {
                            isActive = false
                            detectedToken = nil
                            navigationState.selectedTab = .explore
                            navigationState.explorePath = [.cafeAfterCheckIn(cafe)]
                        } else {
                            detectedToken = nil
                        }
                    }
                )
                .id(token.id)
            }
        }
    }

    // MARK: - JWT helpers

    private func decodeCafeName(from jwt: String) -> String? {
        let parts = jwt.split(separator: ".")
        guard parts.count == 3 else { return nil }
        var b64 = String(parts[1])
            .replacingOccurrences(of: "-", with: "+")
            .replacingOccurrences(of: "_", with: "/")
        while b64.count % 4 != 0 { b64 += "=" }
        guard let data = Data(base64Encoded: b64),
              let json = try? JSONSerialization.jsonObject(with: data) as? [String: Any]
        else { return nil }
        return json["cafeName"] as? String
    }

    private func verifyAndDecodeJWT(_ jwt: String) throws -> [String: Any] {
        let parts = jwt.split(separator: ".")
        guard parts.count == 3 else { throw CheckInError.invalidToken }

        // Decode payload
        var payloadB64 = String(parts[1])
            .replacingOccurrences(of: "-", with: "+")
            .replacingOccurrences(of: "_", with: "/")
        while payloadB64.count % 4 != 0 { payloadB64 += "=" }
        guard let payloadData = Data(base64Encoded: payloadB64),
              let json = try? JSONSerialization.jsonObject(with: payloadData) as? [String: Any]
        else { throw CheckInError.invalidToken }

        // Decode signature
        var sigB64 = String(parts[2])
            .replacingOccurrences(of: "-", with: "+")
            .replacingOccurrences(of: "_", with: "/")
        while sigB64.count % 4 != 0 { sigB64 += "=" }
        guard let signatureData = Data(base64Encoded: sigB64) else { throw CheckInError.invalidToken }

        // Verify RS256 signature over "header.payload"
        guard let signedData = "\(parts[0]).\(parts[1])".data(using: .utf8) else { throw CheckInError.invalidToken }
        let publicKey = try loadPublicKey()
        var cfError: Unmanaged<CFError>?
        guard SecKeyVerifySignature(publicKey, .rsaSignatureMessagePKCS1v15SHA256,
                                    signedData as CFData, signatureData as CFData, &cfError)
        else { throw CheckInError.invalidSignature }

        return json
    }

    private func loadPublicKey() throws -> SecKey {
        // PKCS#1 RSA public key (BEGIN RSA PUBLIC KEY) — no header stripping needed
        let pem = """
            MIIBCgKCAQEAzVzkgAkc9RjSHYnV8Tbxw1ErDwwb6M33H/QulcjMIoakTZYdOcvN\
            GDSsG/Lf7YNjb0aLVOyQ5rRYUpTZFvCanNKDaZNxbA36U13JPu8C+WgGG/OHwedW\
            heXrbu+e5BwZNm3kIEBDREQI4mLh15e89UUZdKANkHF/OZEYIKAGAK4DySVQX5zj\
            fsPZlId3hiJ9ncXURxkB5f4YIkuGR2KUPfLe3jBrTW0WzEPA7UfB4eYrVj2zHLMY\
            pwhf0tqT++tASU8SoY/KO87oTF8HO0zYTMh0wyYSGU3mqb4Y+yV+Mz7E1qvfMkRQ\
            DUAuKFha0RqLIgE0o/0jz0ZptQu/wwdRwwIDAQAB
            """
        guard let keyData = Data(base64Encoded: pem, options: .ignoreUnknownCharacters) else {
            throw CheckInError.invalidToken
        }
        let attributes: [String: Any] = [
            kSecAttrKeyType as String: kSecAttrKeyTypeRSA,
            kSecAttrKeyClass as String: kSecAttrKeyClassPublic,
            kSecAttrKeySizeInBits as String: 2048
        ]
        var cfError: Unmanaged<CFError>?
        guard let key = SecKeyCreateWithData(keyData as CFData, attributes as CFDictionary, &cfError) else {
            throw CheckInError.invalidToken
        }
        return key
    }

    private func postCheckIn(token: String) async throws {
        guard let url = URL(string: "\(Config.baseURL)/check-in") else { return }
        struct Body: Encodable { let qrToken: String }
        let json = try JSONEncoder().encode(Body(qrToken: token))
        do {
            _ = try await apiClient.post(url, json: json)
        } catch let error as APIClient.APIError {
            switch error.statusCode {
            case 410: throw CheckInError.staleStaticQr
            case 429: throw CheckInError.checkInCooldown
            default:  throw CheckInError.server(error.message)
            }
        }
    }

    private func fetchCafe(cafeId: String?) async throws -> Cafe {
        guard let cafeId, let id = UUID(uuidString: cafeId),
              let url = URL(string: "\(Config.baseURL)/vendors/\(id)") else {
            throw CheckInError.invalidToken
        }
        do {
            let data = try await apiClient.get(url)
            return try JSONDecoder().decode(Cafe.self, from: data)
        } catch {
            throw CheckInError.failed
        }
    }
}

#Preview {
    let mockAPI = MockAPIClient()
    ScanView(apiClient: mockAPI)
        .environment(AppNavigationState())
}
