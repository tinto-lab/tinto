import SwiftUI

struct CafeOwnerDetailView: View {
    @State private var viewModel: CafeOwnerViewModel
    @State private var showCreateSheet = false
    @State private var goalCountInput = 5

    init(cafe: Cafe, apiClient: APIClientProtocol = APIClient.shared) {
        self._viewModel = State(initialValue: CafeOwnerViewModel(cafe: cafe, apiClient: apiClient))
    }

    var body: some View {
        ScrollView {
            VStack(spacing: 24) {
                VStack(spacing: 12) {
                    HStack {
                        Text("Venue")
                            .font(.subheadline).fontWeight(.semibold)
                            .foregroundStyle(Color.claudeSubtle)
                        Spacer()
                        NavigationLink(value: CafeManagementDestination.cafeDetailOwner(viewModel.cafe)) {
                            Image(systemName: "pencil")
                                .foregroundStyle(Color.claudeInk)
                        }
                    }
                    .padding(.horizontal, 4)
                    CafeInfoCard(cafe: viewModel.cafe)
                }

                VStack(spacing: 12) {
                    sectionHeader("Loyalty Programs", action: {
                        goalCountInput = 5
                        showCreateSheet = true
                    })
                    programsContent
                }
            }
            .padding(20)
        }
        .background(Color.claudeBackground.ignoresSafeArea())
        .navigationTitle(viewModel.cafe.name)
        .navigationBarTitleDisplayMode(.inline)
        .task { await viewModel.load() }
        .onAppear { Task { await viewModel.reloadCafe() } }
        .sheet(isPresented: $showCreateSheet) {
            CafeProgramSheet(goalCount: $goalCountInput) {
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

    @ViewBuilder
    private var programsContent: some View {
        if viewModel.isLoading {
            ProgressView()
                .frame(maxWidth: .infinity)
                .padding(.top, 40)
        } else if viewModel.programs.isEmpty {
            emptyProgramsState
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

    private var emptyProgramsState: some View {
        VStack(spacing: 16) {
            Image(systemName: "star.circle")
                .font(.system(size: 48))
                .foregroundStyle(Color.claudeSubtle)
            Text("No Programs Yet")
                .font(.title2).bold()
                .foregroundStyle(Color.claudeInk)
            Text("Create a loyalty program to start rewarding your customers.")
                .foregroundStyle(Color.claudeSubtle)
                .multilineTextAlignment(.center)
            Button("Create First Program") {
                goalCountInput = 5
                showCreateSheet = true
            }
            .buttonStyle(.borderedProminent)
            .tint(Color.claudeInk)
        }
        .frame(maxWidth: .infinity)
        .padding()
    }

    private func sectionHeader(_ title: String, action: (() -> Void)? = nil, actionIcon: String = "plus") -> some View {
        HStack {
            Text(title)
                .font(.subheadline).fontWeight(.semibold)
                .foregroundStyle(Color.claudeSubtle)
            Spacer()
            if let action {
                Button(action: action) {
                    Image(systemName: actionIcon)
                        .foregroundStyle(Color.claudeInk)
                }
            }
        }
        .padding(.horizontal, 4)
    }
}

private struct CafeInfoCard: View {
    let cafe: Cafe

    private var hasAnyDetail: Bool {
        !(cafe.address?.isEmpty ?? true) || !(cafe.country?.isEmpty ?? true) ||
        cafe.email != nil || cafe.phoneNumber != nil ||
        cafe.instagramURL != nil
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            if !hasAnyDetail {
                Text("No details yet")
                    .font(.subheadline)
                    .foregroundStyle(Color.claudeSubtle)
                    .frame(maxWidth: .infinity, alignment: .leading)
            } else {
                if let address = cafe.address, !address.isEmpty {
                    infoRow(icon: "mappin", value: cafe.country.map { "\(address), \($0)" } ?? address)
                } else if let country = cafe.country, !country.isEmpty {
                    infoRow(icon: "mappin", value: country)
                }
                if let email = cafe.email {
                    infoRow(icon: "envelope", value: email)
                }
                if let phone = cafe.phoneNumber {
                    infoRow(icon: "phone", value: phone)
                }
                if let instagram = cafe.instagramURL {
                    infoRow(icon: "camera", value: instagram)
                }
            }
        }
        .padding(16)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(Color.claudeBackground)
        .cornerRadius(12)
        .shadow(color: Color.claudeInk.opacity(0.06), radius: 4, y: 2)
    }

    private func infoRow(icon: String, value: String) -> some View {
        HStack(alignment: .top, spacing: 8) {
            Image(systemName: icon)
                .font(.subheadline)
                .foregroundStyle(Color.claudeSubtle)
                .frame(width: 18)
            Text(value)
                .font(.subheadline)
                .foregroundStyle(Color.claudeInk)
        }
    }
}

private struct ProgramRow: View {
    let program: LoyaltyProgram
    let stats: ProgramStats?
    let isSaving: Bool
    let onToggleActive: () -> Void

    @State private var showConfirmation = false

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack {
                Text("\(program.goalCount) check-ins")
                    .fontWeight(.medium)
                    .foregroundStyle(Color.claudeInk)
                Spacer()
                Text(program.active ? "Active" : "Archived")
                    .font(.caption)
                    .fontWeight(.medium)
                    .foregroundStyle(program.active ? Color.claudeInk : Color.claudeSubtle)
                    .padding(.horizontal, 10)
                    .padding(.vertical, 4)
                    .background(
                        Capsule()
                            .stroke(program.active ? Color.claudeInk : Color.claudeSubtle, lineWidth: 1)
                    )
            }
            HStack {
                Text(program.createdAt, format: .dateTime.month(.abbreviated).day().year())
                    .font(.caption)
                    .foregroundStyle(Color.claudeSubtle)
                Spacer()
                Button(program.active ? "Archive" : "Restore") {
                    showConfirmation = true
                }
                .font(.caption)
                .fontWeight(.medium)
                .foregroundStyle(program.active ? Color.red.opacity(0.85) : Color.claudeSubtle)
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
        .background(Color.claudeBackground)
        .cornerRadius(12)
        .shadow(color: Color.claudeInk.opacity(0.06), radius: 4, y: 2)
        .fullScreenCover(isPresented: $showConfirmation) {
            ZStack {
                Color.black.opacity(0.35)
                    .ignoresSafeArea()
                    .onTapGesture { showConfirmation = false }
                VStack(spacing: 20) {
                    Text(program.active ? "Archive this program?" : "Restore this program?")
                        .font(.headline)
                        .foregroundStyle(Color.claudeInk)
                    Text(program.active
                         ? "Customers won't be able to earn new stamps. Existing loyalty cards won't be affected."
                         : "Customers will be able to earn stamps on this program again.")
                        .font(.subheadline)
                        .foregroundStyle(Color.claudeSubtle)
                        .multilineTextAlignment(.center)
                    HStack(spacing: 12) {
                        Button("Cancel") {
                            showConfirmation = false
                        }
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 12)
                        .background(Color.claudeInk)
                        .foregroundStyle(.white)
                        .cornerRadius(10)
                        Button(program.active ? "Yes, archive it" : "Yes, restore it") {
                            showConfirmation = false
                            onToggleActive()
                        }
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 12)
                        .background(Color.claudeSand)
                        .foregroundStyle(Color.red.opacity(0.85))
                        .cornerRadius(10)
                    }
                }
                .padding(24)
                .background(Color.claudeBackground)
                .cornerRadius(16)
                .padding(.horizontal, 32)
            }
            .presentationBackground(.ultraThinMaterial)
        }
    }

    private func statCell(_ label: String, count: Int) -> some View {
        VStack(spacing: 2) {
            Text("\(count)")
                .font(.subheadline)
                .fontWeight(.semibold)
                .foregroundStyle(Color.claudeInk)
            Text(label)
                .font(.caption2)
                .foregroundStyle(Color.claudeSubtle)
        }
        .frame(maxWidth: .infinity)
        .padding(.vertical, 6)
    }
}

private struct CafeProgramSheet: View {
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

#Preview {
    let mockAPI = MockAPIClient(getStub: { url in
        if url.absoluteString.contains("/all") {
            return try JSONEncoder.api.encode(PreviewMocks.samplePrograms)
        } else if url.absoluteString.contains("/stats") {
            return try JSONEncoder.api.encode(PreviewMocks.sampleStats)
        }
        return Data()
    })
    NavigationStack {
        CafeOwnerDetailView(cafe: PreviewMocks.sampleCafe, apiClient: mockAPI)
    }
}

#Preview("Dark") {
    let mockAPI = MockAPIClient(getStub: { url in
        if url.absoluteString.contains("/all") {
            return try JSONEncoder.api.encode(PreviewMocks.samplePrograms)
        } else if url.absoluteString.contains("/stats") {
            return try JSONEncoder.api.encode(PreviewMocks.sampleStats)
        }
        return Data()
    })
    NavigationStack {
        CafeOwnerDetailView(cafe: PreviewMocks.sampleCafe, apiClient: mockAPI)
    }.preferredColorScheme(.dark)
}
