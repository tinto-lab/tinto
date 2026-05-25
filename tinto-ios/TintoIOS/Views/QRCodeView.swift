import SwiftUI

struct QRCodeView: View {
    @State private var viewModel = QRCodeViewModel()

    var body: some View {
        NavigationStack {
            VStack(spacing: 24) {
                if viewModel.vendors.count > 1 {
                    Picker("Venue", selection: $viewModel.selectedVendor) {
                        ForEach(viewModel.vendors) { vendor in
                            Text(vendor.name).tag(Optional(vendor))
                        }
                    }
                    .pickerStyle(.menu)
                }

                Spacer()

                if viewModel.isLoading {
                    ProgressView("Generating QR code…")
                } else if let image = viewModel.qrImage {
                    Image(uiImage: image)
                        .interpolation(.none)
                        .resizable()
                        .scaledToFit()
                        .frame(width: 280, height: 280)
                        .padding()
                        .background(Color.white)
                        .cornerRadius(12)
                        .shadow(radius: 4)

                    if let name = viewModel.selectedVendor?.name {
                        Text(name)
                            .font(.headline)
                    }

                    Text("Refreshes every 10 minutes")
                        .font(.caption)
                        .foregroundStyle(.secondary)
                } else if let error = viewModel.error {
                    VStack(spacing: 12) {
                        Text(error)
                            .foregroundStyle(.red)
                            .multilineTextAlignment(.center)
                        Button("Retry") { viewModel.refresh() }
                            .buttonStyle(.bordered)
                    }
                    .padding()
                } else if viewModel.vendors.isEmpty && !viewModel.isLoading {
                    Text("No venues found.\nCreate a venue to generate a QR code.")
                        .multilineTextAlignment(.center)
                        .foregroundStyle(.secondary)
                        .padding()
                }

                Spacer()
            }
            .navigationTitle("Your QR Code")
            .task {
                await viewModel.loadVendors()
            }
        }
    }
}

#Preview {
    QRCodeView()
}
