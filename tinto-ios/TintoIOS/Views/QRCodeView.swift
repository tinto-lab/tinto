import SwiftUI

struct QRCodeView: View {
    @State private var viewModel: QRCodeViewModel
    @State private var refreshDisabled = false
    @State private var isRefreshing = false

    init(apiClient: APIClientProtocol = APIClient.shared) {
        self._viewModel = State(initialValue: QRCodeViewModel(apiClient: apiClient))
    }

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 24) {
                    if viewModel.vendors.count > 1 {
                        Picker("Vendor", selection: $viewModel.selectedVendor) {
                            ForEach(viewModel.vendors) { vendor in
                                Text(vendor.name).tag(Optional(vendor))
                            }
                        }
                        .pickerStyle(.menu)
                    }

                    if let image = viewModel.qrImage {
                        Image(uiImage: image)
                            .interpolation(.none)
                            .resizable()
                            .scaledToFit()
                            .frame(width: 280, height: 280)
                            .padding()
                            .background(Color.white)
                            .cornerRadius(12)
                            .shadow(radius: 4)
                            .overlay {
                                if isRefreshing {
                                    ZStack {
                                        Color.black.opacity(0.25).cornerRadius(12)
                                        ProgressView().tint(.white)
                                    }
                                }
                            }

                        if let name = viewModel.selectedVendor?.name {
                            Text(name)
                                .font(.headline)
                        }

                        Button {
                            guard !refreshDisabled else { return }
                            refreshDisabled = true
                            Task {
                                isRefreshing = true
                                async let pause: Void = Task.sleep(nanoseconds: 2_000_000_000)
                                await viewModel.refresh()
                                isRefreshing = false
                                try? await pause
                                refreshDisabled = false
                            }
                        } label: {
                            Label("Refresh", systemImage: "arrow.clockwise")
                        }
                        .buttonStyle(.bordered)
                        .disabled(refreshDisabled)
                    } else if let error = viewModel.error {
                        VStack(spacing: 12) {
                            Text(error)
                                .foregroundStyle(Color.secondary)
                                .multilineTextAlignment(.center)
                            Button("Retry") { Task { await viewModel.refresh() } }
                                .buttonStyle(.bordered)
                        }
                        .padding()
                    } else if viewModel.vendors.isEmpty {
                        Text("No vendors found.\nCreate a vendor to generate a QR code.")
                            .multilineTextAlignment(.center)
                            .foregroundStyle(.secondary)
                            .padding()
                    }

                    Spacer()
                }
                .padding(.vertical)
            }
            .navigationTitle("Your QR Code")
            .task {
                await viewModel.loadVendors()
            }
        }
    }
}

#Preview {
    let mockAPI = MockAPIClient(getStub: { url in
        if url.absoluteString.contains("/vendors/mine") {
            return try JSONEncoder.api.encode([PreviewMocks.sampleVendor])
        } else if url.absoluteString.contains("/qr-token") {
            return try JSONSerialization.data(withJSONObject: ["token": "dummy-qr-token"])
        }
        return Data()
    })
    QRCodeView(apiClient: mockAPI)
}
