import SwiftUI

struct VendorDetailView: View {
    let vendor: Vendor
    @State private var viewModel: VendorDetailViewModel
    @State private var showCreateSheet = false
    @State private var goalCountInput = 5

    init(vendor: Vendor) {
        self.vendor = vendor
        self._viewModel = State(initialValue: VendorDetailViewModel(vendor: vendor))
    }

    var body: some View {
        ScrollView {
            VStack(spacing: 16) {
                if viewModel.isLoading {
                    ProgressView()
                        .frame(maxWidth: .infinity)
                        .padding(.top, 60)
                } else if viewModel.programs.isEmpty {
                    emptyState
                } else {
                    ForEach(viewModel.programs) { program in
                        ProgramRow(
                            program: program,
                            stats: viewModel.statsMap[program.id],
                            isSaving: viewModel.isSaving,
                            onToggleActive: {
                                Task { await viewModel.setActive(!program.active, program: program) }
                            }
                        )
                    }
                }
            }
            .padding(20)
        }
        .background(Color.ghibliBackground.ignoresSafeArea())
        .navigationTitle(vendor.name)
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItem(placement: .navigationBarTrailing) {
                Button {
                    goalCountInput = 5
                    showCreateSheet = true
                } label: {
                    Image(systemName: "plus")
                        .foregroundStyle(Color.ghibliInk)
                }
            }
        }
        .task { await viewModel.load() }
        .sheet(isPresented: $showCreateSheet) {
            VendorProgramSheet(goalCount: $goalCountInput) {
                Task {
                    await viewModel.createProgram(goalCount: goalCountInput)
                    showCreateSheet = false
                }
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

    private var emptyState: some View {
        VStack(spacing: 16) {
            Spacer().frame(height: 40)
            Image(systemName: "star.circle")
                .font(.system(size: 48))
                .foregroundStyle(Color.ghibliSubtle)
            Text("No Programs Yet")
                .font(.title2).bold()
                .foregroundStyle(Color.ghibliInk)
            Text("Create a loyalty program to start rewarding your customers.")
                .foregroundStyle(Color.ghibliSubtle)
                .multilineTextAlignment(.center)
            Button("Create First Program") {
                goalCountInput = 5
                showCreateSheet = true
            }
            .buttonStyle(.borderedProminent)
            .tint(Color.ghibliInk)
        }
        .frame(maxWidth: .infinity)
        .padding()
    }
}

private struct ProgramRow: View {
    let program: LoyaltyProgram
    let stats: ProgramStats?
    let isSaving: Bool
    let onToggleActive: () -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack {
                Text("\(program.goalCount) check-ins")
                    .fontWeight(.medium)
                    .foregroundStyle(Color.ghibliInk)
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
            HStack {
                Text(program.createdAt, format: .dateTime.month(.abbreviated).day().year())
                    .font(.caption)
                    .foregroundStyle(Color.ghibliSubtle)
                Spacer()
                Button(program.active ? "Archive" : "Restore") {
                    onToggleActive()
                }
                .font(.caption)
                .fontWeight(.medium)
                .foregroundStyle(program.active ? Color.red.opacity(0.85) : Color.ghibliSubtle)
                .disabled(isSaving)
            }
            if let stats {
                Divider()
                HStack(spacing: 0) {
                    statCell("Active", count: stats.activeCount)
                    Divider().frame(height: 28)
                    statCell("Redeemable", count: stats.redeemableCount)
                    Divider().frame(height: 28)
                    statCell("Redeemed", count: stats.redeemedCount)
                }
                .padding(.top, 2)
            }
        }
        .padding(16)
        .background(Color.white)
        .cornerRadius(12)
        .shadow(color: Color.ghibliInk.opacity(0.06), radius: 4, y: 2)
    }

    private func statCell(_ label: String, count: Int) -> some View {
        VStack(spacing: 2) {
            Text("\(count)")
                .font(.subheadline)
                .fontWeight(.semibold)
                .foregroundStyle(Color.ghibliInk)
            Text(label)
                .font(.caption2)
                .foregroundStyle(Color.ghibliSubtle)
        }
        .frame(maxWidth: .infinity)
        .padding(.vertical, 6)
    }
}


private struct VendorProgramSheet: View {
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
            .navigationTitle("New Program")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel") { dismiss() }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Create", action: onSave)
                }
            }
        }
    }
}
