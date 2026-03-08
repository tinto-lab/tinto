import SwiftUI

struct ScanView: View {
    @State private var viewModel = ScanViewModel()

    var body: some View {
        NavigationStack {
            VStack(spacing: 24) {
                Spacer()
                
                // NFC Icon with animation
                ZStack {
                    Circle()
                        .fill(Color.blue.opacity(0.1))
                        .frame(width: 200, height: 200)
                    
                    if viewModel.isScanning {
                        Circle()
                            .stroke(Color.blue, lineWidth: 3)
                            .frame(width: 200, height: 200)
                            .scaleEffect(viewModel.isScanning ? 1.2 : 1.0)
                            .opacity(viewModel.isScanning ? 0.0 : 1.0)
                            .animation(.easeOut(duration: 1.5).repeatForever(autoreverses: false), value: viewModel.isScanning)
                    }
                    
                    Image(systemName: statusIcon)
                        .font(.system(size: 80))
                        .foregroundColor(statusColor)
                        .symbolEffect(.bounce, value: viewModel.scanStatus)
                }
                
                // Status message
                VStack(spacing: 8) {
                    Text(statusTitle)
                        .font(.title2)
                        .fontWeight(.bold)
                        .foregroundColor(statusColor)
                    
                    Text(viewModel.scanMessage)
                        .font(.body)
                        .foregroundColor(.secondary)
                        .multilineTextAlignment(.center)
                        .padding(.horizontal)
                }
                
                Spacer()
                
                // Display scanned cafe info if successful
                if case .success = viewModel.scanStatus,
                   let cafe = viewModel.scannedCafe {
                    VStack(spacing: 12) {
                        CardView(title: cafe.name, subtitle: cafe.address)
                            .padding(.horizontal)
                        
                        NavigationLink(destination: CafeDetailView(cafe: cafe)) {
                            Text("View Cafe Details")
                                .font(.subheadline)
                                .foregroundColor(.blue)
                        }
                    }
                    .transition(.move(edge: .bottom).combined(with: .opacity))
                }
                
                Spacer()
                
                // Action buttons
                VStack(spacing: 16) {
                    if !viewModel.isNFCAvailable {
                        Text("NFC is not available on this device")
                            .font(.caption)
                            .foregroundColor(.red)
                            .padding()
                            .background(Color.red.opacity(0.1))
                            .cornerRadius(8)
                    }
                    
                    if case .idle = viewModel.scanStatus {
                        Button(action: {
                            viewModel.startScanning()
                        }) {
                            HStack {
                                Image(systemName: "wave.3.right")
                                Text("Scan NFC Tag")
                                    .fontWeight(.semibold)
                            }
                            .frame(maxWidth: .infinity)
                            .padding()
                            .background(Color.blue)
                            .foregroundColor(.white)
                            .cornerRadius(12)
                        }
                        .disabled(!viewModel.isNFCAvailable)
                    } else if case .scanning = viewModel.scanStatus {
                        Button(action: {
                            viewModel.stopScanning()
                        }) {
                            HStack {
                                Image(systemName: "xmark")
                                Text("Cancel Scan")
                                    .fontWeight(.semibold)
                            }
                            .frame(maxWidth: .infinity)
                            .padding()
                            .background(Color.red)
                            .foregroundColor(.white)
                            .cornerRadius(12)
                        }
                    } else {
                        Button(action: {
                            viewModel.reset()
                        }) {
                            HStack {
                                Image(systemName: "arrow.clockwise")
                                Text("Scan Again")
                                    .fontWeight(.semibold)
                            }
                            .frame(maxWidth: .infinity)
                            .padding()
                            .background(Color.blue)
                            .foregroundColor(.white)
                            .cornerRadius(12)
                        }
                    }
                    
                    // Info text
                    Text("Hold your iPhone near a cafe's NFC tag to check in")
                        .font(.caption)
                        .foregroundColor(.secondary)
                        .multilineTextAlignment(.center)
                }
                .padding(.horizontal, 24)
                .padding(.bottom, 24)
            }
            .navigationTitle("Check In")
            .navigationBarTitleDisplayMode(.inline)
        }
    }
    
    // MARK: - Computed Properties
    
    private var statusIcon: String {
        switch viewModel.scanStatus {
        case .idle:
            return "wave.3.right.circle"
        case .scanning:
            return "wave.3.right.circle.fill"
        case .success:
            return "checkmark.circle.fill"
        case .error:
            return "exclamationmark.triangle.fill"
        }
    }
    
    private var statusColor: Color {
        switch viewModel.scanStatus {
        case .idle:
            return .blue
        case .scanning:
            return .blue
        case .success:
            return .green
        case .error:
            return .red
        }
    }
    
    private var statusTitle: String {
        switch viewModel.scanStatus {
        case .idle:
            return "Ready to Scan"
        case .scanning:
            return "Scanning..."
        case .success:
            return "Check-in Successful!"
        case .error:
            return "Scan Failed"
        }
    }
}

#Preview {
    ScanView()
}
