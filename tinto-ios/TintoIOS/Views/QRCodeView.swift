import SwiftUI

struct QRCodeView: View {
    @State private var viewModel = QRCodeViewModel()
    @State private var refreshDisabled = false
    @State private var isRefreshing = false
    @State private var showProgramSheet = false
    @State private var goalCountInput = 5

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

                        LoyaltyProgramOwnerSection(
                            program: viewModel.loyaltyProgram,
                            onSetProgram: { showProgramSheet = true }
                        )
                        .padding(.horizontal)
                    } else if let error = viewModel.error {
                        VStack(spacing: 12) {
                            Text(error)
                                .foregroundStyle(Color.ghibliTerracotta)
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
            .sheet(isPresented: $showProgramSheet) {
                SetProgramSheet(
                    current: viewModel.loyaltyProgram,
                    goalCount: $goalCountInput
                ) {
                    Task {
                        await viewModel.createLoyaltyProgram(goalCount: goalCountInput)
                        showProgramSheet = false
                    }
                }
            }
        }
    }
}

private struct LoyaltyProgramOwnerSection: View {
    let program: LoyaltyProgram?
    let onSetProgram: () -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            Text("Loyalty Program")
                .font(.title3)
                .bold()

            HStack {
                if let program {
                    VStack(alignment: .leading, spacing: 4) {
                        Text("Current goal")
                            .font(.caption)
                            .foregroundStyle(.secondary)
                        Text("\(program.goalCount) check-ins")
                            .font(.body)
                    }
                } else {
                    Text("No loyalty program set")
                        .foregroundStyle(.secondary)
                        .font(.subheadline)
                }
                Spacer()
                Button(program == nil ? "Set Program" : "Update") {
                    onSetProgram()
                }
                .buttonStyle(.bordered)
            }
        }
        .padding()
        .background(Color.ghibliSurface)
        .cornerRadius(12)
        .shadow(color: Color.ghibliInk.opacity(0.08), radius: 4)
    }
}

private struct SetProgramSheet: View {
    let current: LoyaltyProgram?
    @Binding var goalCount: Int
    let onSave: () -> Void
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        NavigationStack {
            Form {
                Section("How many check-ins to earn a reward?") {
                    Stepper("\(goalCount) check-ins", value: $goalCount, in: 1...50)
                }
            }
            .navigationTitle(current == nil ? "Set Loyalty Program" : "Update Program")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel") { dismiss() }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Save", action: onSave)
                }
            }
            .onAppear {
                if let current { goalCount = current.goalCount }
            }
        }
    }
}

#Preview {
    QRCodeView()
}
