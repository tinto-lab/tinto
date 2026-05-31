import SwiftUI

struct VendorDetailView: View {
    let vendor: Vendor
    @State private var viewModel: VendorDetailViewModel
    @State private var showProgramSheet = false
    @State private var goalCountInput = 5

    init(vendor: Vendor) {
        self.vendor = vendor
        self._viewModel = State(initialValue: VendorDetailViewModel(vendor: vendor))
    }

    var body: some View {
        ScrollView {
            VStack(spacing: 20) {
                if viewModel.isLoading {
                    ProgressView()
                        .frame(maxWidth: .infinity)
                        .padding(.top, 60)
                } else {
                    ProgramCard(
                        program: viewModel.program,
                        onSetProgram: { showProgramSheet = true }
                    )

                    if viewModel.program != nil, let stats = viewModel.stats {
                        StatsRow(stats: stats)
                    }

                    if let program = viewModel.program {
                        ProgramActionSection(
                            isActive: program.active,
                            isSaving: viewModel.isSaving,
                            error: viewModel.error,
                            onArchive: { Task { await viewModel.setActive(false) } },
                            onRestore: { Task { await viewModel.setActive(true) } }
                        )
                    }
                }
            }
            .padding(20)
        }
        .background(Color.ghibliBackground.ignoresSafeArea())
        .navigationTitle(vendor.name)
        .navigationBarTitleDisplayMode(.inline)
        .task { await viewModel.load() }
        .sheet(isPresented: $showProgramSheet) {
            VendorProgramSheet(
                current: viewModel.program,
                goalCount: $goalCountInput
            ) {
                Task {
                    await viewModel.createOrUpdateProgram(goalCount: goalCountInput)
                    showProgramSheet = false
                }
            }
        }
    }
}

private struct ProgramCard: View {
    let program: LoyaltyProgram?
    let onSetProgram: () -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            Text("Loyalty Program")
                .font(.headline)
                .foregroundStyle(Color.ghibliInk)

            if let program {
                HStack {
                    VStack(alignment: .leading, spacing: 4) {
                        Text("Goal")
                            .font(.caption)
                            .foregroundStyle(Color.ghibliSubtle)
                        Text("\(program.goalCount) check-ins")
                            .foregroundStyle(Color.ghibliInk)
                    }
                    Spacer()
                    Text(program.active ? "Active" : "Archived")
                        .font(.caption)
                        .fontWeight(.medium)
                        .foregroundStyle(program.active ? Color.ghibliInk : Color.ghibliSubtle)
                        .padding(.horizontal, 10)
                        .padding(.vertical, 4)
                        .background(
                            Capsule()
                                .stroke(program.active ? Color.ghibliInk : Color.ghibliSubtle, lineWidth: 1)
                        )
                }
                Button("Update Goal") { onSetProgram() }
                    .font(.subheadline)
                    .foregroundStyle(Color.ghibliSubtle)
            } else {
                Button("Set Up Loyalty Program") { onSetProgram() }
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 10)
                    .background(Color.ghibliInk)
                    .foregroundStyle(Color.ghibliBackground)
                    .cornerRadius(10)
            }
        }
        .padding(16)
        .background(Color.white)
        .cornerRadius(12)
        .shadow(color: Color.ghibliInk.opacity(0.06), radius: 4, y: 2)
    }
}

private struct StatsRow: View {
    let stats: ProgramStats

    var body: some View {
        HStack(spacing: 12) {
            StatTile(label: "Active", count: stats.activeCount)
            StatTile(label: "Redeemable", count: stats.redeemableCount)
            StatTile(label: "Redeemed", count: stats.redeemedCount)
        }
    }
}

private struct StatTile: View {
    let label: String
    let count: Int

    var body: some View {
        VStack(spacing: 4) {
            Text("\(count)")
                .font(.title2)
                .fontWeight(.semibold)
                .foregroundStyle(Color.ghibliInk)
            Text(label)
                .font(.caption)
                .foregroundStyle(Color.ghibliSubtle)
        }
        .frame(maxWidth: .infinity)
        .padding(.vertical, 16)
        .background(Color.white)
        .cornerRadius(12)
        .shadow(color: Color.ghibliInk.opacity(0.06), radius: 4, y: 2)
    }
}

private struct ProgramActionSection: View {
    let isActive: Bool
    let isSaving: Bool
    let error: String?
    let onArchive: () -> Void
    let onRestore: () -> Void

    var body: some View {
        VStack(spacing: 12) {
            if let error {
                Text(error)
                    .font(.caption)
                    .foregroundStyle(.red)
                    .multilineTextAlignment(.center)
            }

            if isActive {
                Button(action: onArchive) {
                    Group {
                        if isSaving {
                            ProgressView().tint(.white)
                        } else {
                            Text("Archive Program")
                        }
                    }
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 12)
                }
                .background(Color.red.opacity(0.85))
                .foregroundStyle(Color.white)
                .cornerRadius(10)
                .disabled(isSaving)
            } else {
                Button(action: onRestore) {
                    Group {
                        if isSaving {
                            ProgressView()
                        } else {
                            Text("Restore Program")
                        }
                    }
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 12)
                }
                .background(Color.ghibliSand)
                .foregroundStyle(Color.ghibliInk)
                .cornerRadius(10)
                .disabled(isSaving)
            }
        }
        .padding(16)
        .background(Color.white)
        .cornerRadius(12)
        .shadow(color: Color.ghibliInk.opacity(0.06), radius: 4, y: 2)
    }
}

private struct VendorProgramSheet: View {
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
            .navigationTitle(current == nil ? "Set Loyalty Program" : "Update Goal")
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
