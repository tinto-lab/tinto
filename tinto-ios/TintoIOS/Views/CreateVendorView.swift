import SwiftUI

struct CreateVendorView: View {
    let onCreated: (Vendor) -> Void
    @State private var viewModel = CreateVendorViewModel()
    @State private var showNameError = false

    var body: some View {
        Form {
            Section("Venue") {
                TextField("Name", text: $viewModel.name)
                    .foregroundStyle(Color.ghibliInk)
                    .onChange(of: viewModel.name) { _, _ in
                        if showNameError && !viewModel.name.isEmpty { showNameError = false }
                    }
                if showNameError {
                    Text("Name is required")
                        .font(.caption)
                        .foregroundStyle(.red)
                }
                TextField("Instagram URL", text: $viewModel.instagramUrl)
                    .foregroundStyle(Color.ghibliInk)
                    .keyboardType(.URL)
                    .autocorrectionDisabled()
                    .textInputAutocapitalization(.never)
            }

            Section("Contact") {
                TextField("Email", text: $viewModel.email)
                    .foregroundStyle(Color.ghibliInk)
                    .keyboardType(.emailAddress)
                    .autocorrectionDisabled()
                    .textInputAutocapitalization(.never)
                TextField("Phone", text: $viewModel.phoneNumber)
                    .foregroundStyle(Color.ghibliInk)
                    .keyboardType(.phonePad)
            }

            Section("Location") {
                TextField("Address", text: $viewModel.address)
                    .foregroundStyle(Color.ghibliInk)
                TextField("Country", text: $viewModel.country)
                    .foregroundStyle(Color.ghibliInk)
                locationRow
            }
        }
        .scrollContentBackground(.hidden)
        .background(Color.ghibliBackground.ignoresSafeArea())
        .navigationTitle("New Venue")
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItem(placement: .navigationBarTrailing) {
                Button("Save") {
                    guard viewModel.nameIsValid else {
                        showNameError = true
                        return
                    }
                    Task {
                        if let vendor = await viewModel.createVendor() {
                            onCreated(vendor)
                        }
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
                    .foregroundStyle(Color.ghibliInk)
            }

        case .requesting:
            HStack {
                ProgressView()
                    .padding(.trailing, 4)
                Text("Getting location…")
                    .foregroundStyle(Color.ghibliSubtle)
            }

        case .granted:
            HStack {
                Image(systemName: "checkmark.circle.fill")
                    .foregroundStyle(Color.ghibliInk)
                if let lat = viewModel.latitude, let lon = viewModel.longitude {
                    Text(String(format: "%.5f, %.5f", lat, lon))
                        .font(.caption)
                        .foregroundStyle(Color.ghibliSubtle)
                }
                Spacer()
                Button("Update") { viewModel.requestLocation() }
                    .font(.caption)
                    .foregroundStyle(Color.ghibliSubtle)
            }

        case .denied:
            Label("Location unavailable", systemImage: "location.slash")
                .foregroundStyle(Color.ghibliSubtle)
        }
    }
}
