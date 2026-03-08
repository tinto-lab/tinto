import Foundation
@preconcurrency import CoreNFC

@MainActor
@Observable
class ScanViewModel: NSObject {
    var isScanning = false
    var scanMessage = "Tap 'Scan NFC Tag' to check in at a cafe"
    var scanStatus: ScanStatus = .idle
    var scannedCafe: Cafe?
    
    private var nfcSession: NFCNDEFReaderSession?
    
    enum ScanStatus: Equatable {
        case idle
        case scanning
        case success(String)
        case error(String)
    }
    
    // Check if NFC is available on this device
    var isNFCAvailable: Bool {
        NFCNDEFReaderSession.readingAvailable
    }
    
    func startScanning() {
        guard NFCNDEFReaderSession.readingAvailable else {
            scanStatus = .error("NFC is not available on this device")
            return
        }
        
        nfcSession = NFCNDEFReaderSession(
            delegate: self,
            queue: nil,
            invalidateAfterFirstRead: false
        )
        
        nfcSession?.alertMessage = "Hold your iPhone near the cafe's NFC tag"
        nfcSession?.begin()
        
        isScanning = true
        scanStatus = .scanning
        scanMessage = "Ready to scan. Hold your iPhone near the NFC tag..."
    }
    
    func stopScanning() {
        nfcSession?.invalidate()
        isScanning = false
    }
    
    private func processNFCTag(identifier: String) async {
        // Here you would make an API call to check in at the cafe
        // For now, we'll simulate the process
        
        do {
            // Simulate API call
            try await Task.sleep(for: .seconds(1))
            
            // Mock success response
            let cafe = Cafe(
                id: UUID(),
                name: "Demo Cafe",
                address: "123 Coffee Street",
                country: "Spain",
                instagramURL: nil,
                email: nil,
                phoneNumber: nil,
                location: nil
            )
            
            scannedCafe = cafe
            scanStatus = .success("Successfully checked in at \(cafe.name)!")
            scanMessage = "Check-in complete!"
            
        } catch {
            scanStatus = .error("Failed to check in: \(error.localizedDescription)")
            scanMessage = "Check-in failed. Please try again."
        }
    }
    
    func reset() {
        scanStatus = .idle
        scanMessage = "Tap 'Scan NFC Tag' to check in at a cafe"
        scannedCafe = nil
    }
}

// MARK: - NFCNDEFReaderSessionDelegate
extension ScanViewModel: NFCNDEFReaderSessionDelegate {
    nonisolated func readerSession(_ session: NFCNDEFReaderSession, didInvalidateWithError error: Error) {
        Task { @MainActor in
            isScanning = false
            
            // Check if it was user cancellation
            if let nfcError = error as? NFCReaderError {
                if nfcError.code == .readerSessionInvalidationErrorUserCanceled {
                    scanStatus = .idle
                    scanMessage = "Scan cancelled"
                    return
                }
            }
            
            // Only show error if we're not already in a success state
            if case .success = scanStatus {
                return
            }
            
            scanStatus = .error("Scanning failed: \(error.localizedDescription)")
            scanMessage = "Scan failed. Please try again."
        }
    }
    
    nonisolated func readerSession(_ session: NFCNDEFReaderSession, didDetectNDEFs messages: [NFCNDEFMessage]) {
        Task { @MainActor in
            guard let message = messages.first,
                  let record = message.records.first else {
                session.alertMessage = "Invalid NFC tag format"
                session.invalidate()
                scanStatus = .error("Invalid NFC tag")
                return
            }
            
            // Extract the payload from the NFC tag
            let payload = String(data: record.payload, encoding: .utf8) ?? ""
            
            session.alertMessage = "Tag detected! Processing..."
            
            await processNFCTag(identifier: payload)
            
            // Keep session alive briefly to show success message
            DispatchQueue.main.asyncAfter(deadline: .now() + 1) {
                session.alertMessage = "Check-in successful!"
                session.invalidate()
            }
        }
    }
    
    nonisolated func readerSessionDidBecomeActive(_ session: NFCNDEFReaderSession) {
        Task { @MainActor in
            scanMessage = "Ready to scan. Hold your iPhone near the NFC tag..."
        }
    }
}
