import SwiftUI

struct LoyaltyCardView: View {
    let vendorId: UUID
    let cafeName: String
    @Bindable var viewModel: LoyaltyCardViewModel
    @Environment(AuthTokenStore.self) private var authTokenStore

    private var isSignedIn: Bool { authTokenStore.token != nil }

    private var activeCard: LoyaltyCard? {
        viewModel.cards.first { $0.status == .active }
    }

    private var redeemableCards: [LoyaltyCard] {
        viewModel.cards.filter { $0.status == .redeemable }
    }

    private var redeemedCards: [LoyaltyCard] {
        viewModel.cards.filter { $0.status == .redeemed }
    }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 20) {
                if !isSignedIn {
                    SignedOutCardState()
                } else if viewModel.isLoading {
                    ProgressView()
                        .frame(maxWidth: .infinity)
                        .padding(.top, 60)
                } else if viewModel.cards.isEmpty {
                    EmptyCardState(cafeName: cafeName)
                } else {
                    ForEach(redeemableCards) { card in
                        LoyaltyCardTile(card: card, cafeName: cafeName) {
                            await viewModel.redeem(cardId: card.id, vendorId: vendorId)
                        }
                        .padding(.horizontal)
                    }

                    if let card = activeCard {
                        LoyaltyCardTile(card: card, cafeName: cafeName)
                            .padding(.horizontal)
                    }

                    if !redeemedCards.isEmpty {
                        Text("Past Rewards")
                            .font(.headline)
                            .foregroundStyle(Color.claudeInk)
                            .padding(.horizontal)
                            .padding(.top, 8)

                        ForEach(redeemedCards) { card in
                            LoyaltyCardTile(card: card, cafeName: cafeName)
                                .padding(.horizontal)
                        }
                    }
                }
            }
            .padding(.vertical, 24)
        }
        .navigationTitle("Loyalty Card")
        .navigationBarTitleDisplayMode(.inline)
        .background(Color.claudeBackground.ignoresSafeArea())
        .task {
            guard isSignedIn else { return }
            await viewModel.load(vendorId: vendorId)
        }
    }
}

// MARK: - Card tile

private struct LoyaltyCardTile: View {
    let card: LoyaltyCard
    let cafeName: String
    var onRedeem: (() async -> Void)? = nil

    private let columns = Array(repeating: GridItem(.flexible(), spacing: 14), count: 5)
    private var stampsRemaining: Int { card.goalCount - card.stampCount }
    private var isRedeemed: Bool { card.status == .redeemed }
    private var programSince: String {
        card.programStartedAt.formatted(.dateTime.month(.abbreviated).year())
    }

    var body: some View {
        VStack(spacing: 0) {
            // Stamp area
            LazyVGrid(columns: columns, spacing: 14) {
                ForEach(0..<card.goalCount, id: \.self) { index in
                    Image(systemName: index < card.stampCount ? "cup.and.saucer.fill" : "cup.and.saucer")
                        .font(.title)
                        .foregroundStyle(
                            isRedeemed
                                ? Color.secondary.opacity(0.3)
                                : (index < card.stampCount ? Color.claudeCrail : Color.secondary.opacity(0.4))
                        )
                }
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .padding(.horizontal, 20)
            .padding(.vertical, 24)

            Divider().padding(.horizontal, 20)

            if let onRedeem {
                // Redeemable: slide-to-redeem bar
                VStack(alignment: .leading, spacing: 8) {
                    Text(cafeName)
                        .font(.caption2)
                        .foregroundStyle(Color.claudeSubtle)
                    SlideToRedeemBar(onRedeem: onRedeem)
                }
                .padding(.horizontal, 20)
                .padding(.vertical, 14)
            } else {
                // Active or redeemed: plain label
                HStack(alignment: .center) {
                    VStack(alignment: .leading, spacing: 3) {
                        Text(cafeName)
                            .font(.caption2)
                            .foregroundStyle(Color.claudeSubtle)
                        Text(bottomLabel)
                            .font(.subheadline).bold()
                            .foregroundStyle(isRedeemed ? Color.secondary : Color.claudeInk)
                    }
                    Spacer()
                }
                .padding(.horizontal, 20)
                .padding(.vertical, 14)
            }
        }
        .aspectRatio(1.586, contentMode: .fit)
        .background(isRedeemed ? Color.claudeBackground.opacity(0.6) : Color.claudeBackground)
        .clipShape(RoundedRectangle(cornerRadius: 18))
        .shadow(color: Color.claudeInk.opacity(isRedeemed ? 0.04 : 0.08), radius: 8, x: 0, y: 4)
    }

    private var bottomLabel: String {
        let remaining = stampsRemaining == 1 ? "1 stamp to go" : "\(stampsRemaining) stamps to go"
        switch card.status {
        case .active:
            return "Since \(programSince) · \(remaining)"
        case .redeemable:
            return "Reward ready"
        case .redeemed:
            return "Since \(programSince) · Redeemed ✓"
        }
    }
}

// MARK: - Slide to redeem bar

private struct SlideToRedeemBar: View {
    let onRedeem: () async -> Void

    @State private var dragOffset: CGFloat = 0
    @State private var isRedeeming = false

    private let thumbWidth: CGFloat = 52
    private let barHeight: CGFloat = 44

    var body: some View {
        GeometryReader { geo in
            let maxOffset = geo.size.width - thumbWidth - 8

            ZStack(alignment: .leading) {
                // Track
                Capsule()
                    .fill(Color.claudeSand)
                    .frame(height: barHeight)

                // Instruction label — fades out as thumb advances
                Text("Reward ready. Slide to redeem")
                    .font(.caption)
                    .foregroundStyle(Color.claudeSubtle.opacity(
                        isRedeeming ? 0 : max(0, 1 - (dragOffset / max(1, maxOffset)) * 2)
                    ))
                    .frame(maxWidth: .infinity)

                // Thumb
                Group {
                    if isRedeeming {
                        ProgressView()
                            .tint(.white)
                            .frame(width: thumbWidth, height: barHeight)
                            .background(Color.claudeCrail)
                            .clipShape(Capsule())
                    } else {
                        RoundedRectangle(cornerRadius: barHeight / 2)
                            .fill(Color.claudeCrail)
                            .frame(width: thumbWidth, height: barHeight)
                            .overlay {
                                Image(systemName: "chevron.right.2")
                                    .font(.subheadline.bold())
                                    .foregroundStyle(.white)
                            }
                    }
                }
                .offset(x: 4 + dragOffset)
                .gesture(
                    isRedeeming ? nil : DragGesture()
                        .onChanged { value in
                            dragOffset = min(max(0, value.translation.width), maxOffset)
                        }
                        .onEnded { _ in
                            if dragOffset >= maxOffset * 0.9 {
                                dragOffset = maxOffset
                                Task {
                                    isRedeeming = true
                                    await onRedeem()
                                    // only reached if server returned an error — reset
                                    withAnimation(.spring(response: 0.4, dampingFraction: 0.7)) {
                                        dragOffset = 0
                                        isRedeeming = false
                                    }
                                }
                            } else {
                                withAnimation(.spring(response: 0.4, dampingFraction: 0.7)) {
                                    dragOffset = 0
                                }
                            }
                        }
                )
            }
            .frame(height: barHeight)
        }
        .frame(height: barHeight)
    }
}

// MARK: - Empty state

private struct EmptyCardState: View {
    let cafeName: String

    var body: some View {
        VStack(spacing: 16) {
            Image(systemName: "cup.and.saucer")
                .font(.system(size: 56))
                .foregroundStyle(Color.secondary.opacity(0.4))
            Text("Check in at \(cafeName) to start earning stamps!")
                .font(.subheadline)
                .foregroundStyle(.secondary)
                .multilineTextAlignment(.center)
                .padding(.horizontal, 32)
        }
        .frame(maxWidth: .infinity)
        .padding(.top, 60)
    }
}

private struct SignedOutCardState: View {
    var body: some View {
        VStack(spacing: 16) {
            Image(systemName: "creditcard")
                .font(.system(size: 56))
                .foregroundStyle(Color.secondary.opacity(0.4))
            Text("Sign in to view your loyalty card.")
                .font(.subheadline)
                .foregroundStyle(.secondary)
                .multilineTextAlignment(.center)
                .padding(.horizontal, 32)
        }
        .frame(maxWidth: .infinity)
        .padding(.top, 60)
    }
}

// MARK: - Previews

@MainActor
private func makeVM(_ cards: [LoyaltyCard]) -> LoyaltyCardViewModel {
    let mockAPI = MockAPIClient(getStub: { url in
        try JSONEncoder.api.encode(cards)
    })
    let vm = LoyaltyCardViewModel(apiClient: mockAPI)
    vm.cards = cards
    return vm
}

private let sampleVendorId = UUID()

private func card(stamps: Int, goal: Int = 5, status: LoyaltyCard.Status = .active) -> LoyaltyCard {
    LoyaltyCard(id: UUID(), vendorId: sampleVendorId, programId: UUID(),
                goalCount: goal, stampCount: stamps, status: status,
                programStartedAt: Calendar.current.date(byAdding: .month, value: -3, to: .now)!)
}

@MainActor private func previewAuth(signedIn: Bool = true) -> AuthTokenStore {
    AuthTokenStore.shared.token = signedIn ? "preview.signed.in" : nil
    return AuthTokenStore.shared
}

#Preview("In Progress") {
    NavigationStack {
        LoyaltyCardView(vendorId: sampleVendorId, cafeName: "The Daily Grind", viewModel: makeVM([card(stamps: 3)]))
    }
    .environment(previewAuth())
}

#Preview("Reward Ready") {
    NavigationStack {
        LoyaltyCardView(vendorId: sampleVendorId, cafeName: "The Daily Grind", viewModel: makeVM([card(stamps: 5, status: .redeemable)]))
    }
    .environment(previewAuth())
}

#Preview("Active + Redeemable") {
    NavigationStack {
        LoyaltyCardView(vendorId: sampleVendorId, cafeName: "The Daily Grind", viewModel: makeVM([
            card(stamps: 2),
            card(stamps: 5, status: .redeemable),
        ]))
    }
    .environment(previewAuth())
}

#Preview("Two Redeemable") {
    NavigationStack {
        LoyaltyCardView(vendorId: sampleVendorId, cafeName: "The Daily Grind", viewModel: makeVM([
            card(stamps: 5, status: .redeemable),
            card(stamps: 5, status: .redeemable),
        ]))
    }
    .environment(previewAuth())
}

#Preview("Empty") {
    NavigationStack {
        LoyaltyCardView(vendorId: sampleVendorId, cafeName: "The Daily Grind", viewModel: makeVM([]))
    }
    .environment(previewAuth())
}

#Preview("Redeemed") {
    NavigationStack {
        LoyaltyCardView(vendorId: sampleVendorId, cafeName: "The Daily Grind", viewModel: makeVM([card(stamps: 5, status: .redeemed)]))
    }
    .environment(previewAuth())
}

#Preview("Active + Redeemed") {
    NavigationStack {
        LoyaltyCardView(vendorId: sampleVendorId, cafeName: "The Daily Grind", viewModel: makeVM([
            card(stamps: 2),
            card(stamps: 5, status: .redeemed),
        ]))
    }
    .environment(previewAuth())
}

#Preview("Signed Out") {
    NavigationStack {
        LoyaltyCardView(vendorId: sampleVendorId, cafeName: "The Daily Grind", viewModel: makeVM([]))
    }
    .environment(previewAuth(signedIn: false))
}
