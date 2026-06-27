import SwiftUI
import UniformTypeIdentifiers

private struct QRCodeExportImage: Transferable {
    let image: UIImage
    let cafeName: String

    static var transferRepresentation: some TransferRepresentation {
        DataRepresentation(exportedContentType: .png) { item in
            item.image.pngData() ?? Data()
        }
    }
}

struct QRCodeView: View {
    @State private var viewModel: QRCodeViewModel
    @State private var refreshDisabled = false
    @State private var isRefreshing = false
    @State private var showRegenerateConfirmation = false

    init(apiClient: APIClientProtocol = APIClient.shared) {
        self._viewModel = State(initialValue: QRCodeViewModel(apiClient: apiClient))
    }

    private var modeBinding: Binding<Bool> {
        Binding(
            get: { viewModel.isStaticMode },
            set: { newValue in
                guard let cafe = viewModel.selectedCafe else { return }
                Task {
                    if newValue {
                        await viewModel.generateStaticToken(for: cafe)
                    } else {
                        await viewModel.disableStaticQr(for: cafe)
                    }
                }
            }
        )
    }

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 24) {
                    if viewModel.cafes.count > 1 {
                        Picker("Cafe", selection: $viewModel.selectedCafe) {
                            ForEach(viewModel.cafes) { cafe in
                                Text(cafe.name).tag(Optional(cafe))
                            }
                        }
                        .pickerStyle(.menu)
                    }

                    if let image = viewModel.qrImage {
                        Picker("QR Mode", selection: modeBinding) {
                            Text("Dynamic").tag(false)
                            Text("Static").tag(true)
                        }
                        .pickerStyle(.segmented)
                        .padding(.horizontal)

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
                                if isRefreshing || viewModel.isRegenerating {
                                    ZStack {
                                        Color.black.opacity(0.25).cornerRadius(12)
                                        ProgressView().tint(.white)
                                    }
                                }
                            }

                        if let name = viewModel.selectedCafe?.name {
                            Text(name)
                                .font(.headline)
                        }

                        Text(viewModel.isStaticMode ? "Static — no expiry" : "Dynamic — refreshes every 9 min")
                            .font(.caption)
                            .foregroundStyle(Color.claudeSubtle)

                        Button {
                            guard !refreshDisabled && !viewModel.isRegenerating else { return }
                            if viewModel.isStaticMode {
                                showRegenerateConfirmation = true
                            } else {
                                refreshDisabled = true
                                Task {
                                    isRefreshing = true
                                    async let pause: Void = Task.sleep(nanoseconds: 2_000_000_000)
                                    await viewModel.refresh()
                                    isRefreshing = false
                                    try? await pause
                                    refreshDisabled = false
                                }
                            }
                        } label: {
                            Label("Refresh", systemImage: "arrow.clockwise")
                        }
                        .buttonStyle(.bordered)
                        .tint(Color.claudeInk)
                        .disabled(refreshDisabled || viewModel.isRegenerating)
                        .confirmationDialog(
                            "Regenerate Static QR?",
                            isPresented: $showRegenerateConfirmation,
                            titleVisibility: .visible
                        ) {
                            Button("Regenerate — old prints stop working", role: .destructive) {
                                guard let cafe = viewModel.selectedCafe else { return }
                                Task { await viewModel.regenerateStaticToken(for: cafe) }
                            }
                            Button("Cancel", role: .cancel) {}
                        } message: {
                            Text("Any printed QR codes will stop working immediately. Replace them with the new code.")
                        }

                    } else if let error = viewModel.error {
                        VStack(spacing: 12) {
                            Text(error)
                                .foregroundStyle(Color.secondary)
                                .multilineTextAlignment(.center)
                            Button("Retry") { Task { await viewModel.refresh() } }
                                .buttonStyle(.bordered)
                        }
                        .padding()
                    } else if viewModel.cafes.isEmpty {
                        Text("No cafes found.\nCreate a cafe to generate a QR code.")
                            .multilineTextAlignment(.center)
                            .foregroundStyle(.secondary)
                            .padding()
                    }

                    Spacer()
                }
                .padding(.vertical)
            }
            .navigationTitle("Check-In Code")
            .toolbar {
                if let image = viewModel.qrImage, let cafe = viewModel.selectedCafe {
                    ToolbarItem(placement: .navigationBarTrailing) {
                        ShareLink(
                            item: QRCodeExportImage(image: image, cafeName: cafe.name),
                            preview: SharePreview(cafe.name, image: Image(uiImage: image))
                        ) {
                            Image(systemName: "square.and.arrow.up")
                        }
                    }
                }
            }
            .task {
                await viewModel.loadCafes()
            }
        }
    }
}

#Preview("Dynamic Mode") {
    let mockAPI = MockAPIClient(getStub: { url in
        if url.absoluteString.contains("/vendors/mine") {
            return try JSONEncoder().encode([PreviewMocks.sampleCafe])
        } else if url.absoluteString.hasSuffix("/qr-token") {
            return try JSONSerialization.data(withJSONObject: ["token": "dummy-qr-token"])
        }
        return Data()
    })
    QRCodeView(apiClient: mockAPI)
}

#Preview("Static Mode") {
    let staticCafe = Cafe(
        id: PreviewMocks.sampleCafeId,
        name: "The Daily Grind",
        address: "123 Main Street, Downtown",
        country: "United States",
        instagramURL: nil,
        email: nil,
        phoneNumber: nil,
        location: Cafe.Location(latitude: 37.7749, longitude: -122.4194),
        hasActiveLoyaltyProgram: true,
        staticQrEnabled: true
    )
    let mockAPI = MockAPIClient(getStub: { url in
        if url.absoluteString.contains("/vendors/mine") {
            return try JSONEncoder().encode([staticCafe])
        } else if url.absoluteString.hasSuffix("/static-qr-token") {
            return try JSONSerialization.data(withJSONObject: ["token": "dummy-static-qr-token"])
        }
        return Data()
    })
    QRCodeView(apiClient: mockAPI)
}
