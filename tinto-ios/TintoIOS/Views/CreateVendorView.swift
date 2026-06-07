import SwiftUI

struct CreateVendorView: View {
    let existingVendor: Vendor?
    let onSaved: (Vendor) -> Void
    @State private var viewModel: CreateVendorViewModel
    @State private var showNameError = false

    init(existingVendor: Vendor? = nil, apiClient: APIClientProtocol = APIClient.shared, onSaved: @escaping (Vendor) -> Void) {
        self.existingVendor = existingVendor
        self.onSaved = onSaved
        if let existing = existingVendor {
            self._viewModel = State(initialValue: CreateVendorViewModel(existingVendor: existing, apiClient: apiClient))
        } else {
            self._viewModel = State(initialValue: CreateVendorViewModel(apiClient: apiClient))
        }
    }

    var body: some View {
        Form {
            Section("Venue") {
                TextField("Name", text: $viewModel.name)
                    .foregroundStyle(Color.claudeInk)
                    .onChange(of: viewModel.name) { _, _ in
                        if showNameError && !viewModel.name.isEmpty { showNameError = false }
                    }
                if showNameError {
                    Text("Name is required")
                        .font(.caption)
                        .foregroundStyle(.red)
                }
                TextField("Instagram URL", text: $viewModel.instagramUrl)
                    .foregroundStyle(Color.claudeInk)
                    .keyboardType(.URL)
                    .autocorrectionDisabled()
                    .textInputAutocapitalization(.never)
            }

            Section("Contact") {
                TextField("Email", text: $viewModel.email)
                    .foregroundStyle(Color.claudeInk)
                    .keyboardType(.emailAddress)
                    .autocorrectionDisabled()
                    .textInputAutocapitalization(.never)
                TextField("Phone", text: $viewModel.phoneNumber)
                    .foregroundStyle(Color.claudeInk)
                    .keyboardType(.phonePad)
            }

            Section("Location") {
                TextField("Address", text: $viewModel.address)
                    .foregroundStyle(Color.claudeInk)
                TextField("Country", text: $viewModel.country)
                    .foregroundStyle(Color.claudeInk)
                locationRow
            }
        }
        .scrollContentBackground(.hidden)
        .background(Color.claudeBackground.ignoresSafeArea())
        .navigationTitle(existingVendor == nil ? "New Venue" : "Edit Venue")
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItem(placement: .navigationBarTrailing) {
                Button("Save") {
                    guard viewModel.nameIsValid else {
                        showNameError = true
                        return
                    }
                    Task {
                        let vendor: Vendor?
                        if let existing = existingVendor {
                            vendor = await viewModel.updateVendor(id: existing.id)
                        } else {
                            vendor = await viewModel.createVendor()
                        }
                        if let vendor { onSaved(vendor) }
                    }
                }
                .bold()
                .disabled(viewModel.isSaving)
            }
        }
        .alert("Error", isPresented: Binding(
            get: { viewModel.error != nil },
            set: { if !$0 { viewModel.error = nil } }
        )) {
            Button("OK") { viewModel.error = nil }
        } message: {
            Text(viewModel.error ?? "")
        }
    }

    @ViewBuilder
    private var locationRow: some View {
        switch viewModel.locationStatus {
        case .idle:
            Button {
                viewModel.requestLocation()
            } label: {
                Label("Use My Location", systemImage: "location")
                    .foregroundStyle(Color.claudeInk)
            }

        case .requesting:
            HStack {
                ProgressView()
                    .padding(.trailing, 4)
                Text("Getting location…")
                    .foregroundStyle(Color.claudeSubtle)
            }

        case .granted:
            HStack {
                Image(systemName: "checkmark.circle.fill")
                    .foregroundStyle(Color.claudeInk)
                if let lat = viewModel.latitude, let lon = viewModel.longitude {
                    Text(String(format: "%.5f, %.5f", lat, lon))
                        .font(.caption)
                        .foregroundStyle(Color.claudeSubtle)
                }
                Spacer()
                Button("Update") { viewModel.requestLocation() }
                    .font(.caption)
                    .foregroundStyle(Color.claudeSubtle)
            }

        case .denied:
            Label("Location unavailable", systemImage: "location.slash")
                .foregroundStyle(Color.claudeSubtle)
        }
    }
}

#Preview("Create Venue") {
    let mockAPI = MockAPIClient()
    NavigationStack {
        CreateVendorView(apiClient: mockAPI) { _ in }
    }
}

#Preview("Edit Venue") {
    let mockAPI = MockAPIClient()
    NavigationStack {
        CreateVendorView(existingVendor: PreviewMocks.sampleVendor, apiClient: mockAPI) { _ in }
    }
}
