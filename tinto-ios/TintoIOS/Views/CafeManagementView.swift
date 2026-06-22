import SwiftUI

struct CafeManagementView: View {
    @Environment(AppNavigationState.self) private var navigationState
    @State private var viewModel: CafeManagementViewModel

    init(apiClient: APIClientProtocol = APIClient.shared) {
        self._viewModel = State(initialValue: CafeManagementViewModel(apiClient: apiClient))
    }

    var body: some View {
        @Bindable var navigationState = navigationState
        NavigationStack(path: $navigationState.cafeManagementPath) {
            Group {
                if viewModel.isLoading {
                    ProgressView()
                        .frame(maxWidth: .infinity, maxHeight: .infinity)
                } else if let error = viewModel.error {
                    ContentUnavailableView {
                        Label(error, systemImage: "exclamationmark.triangle")
                    } actions: {
                        Button("Retry") {
                            Task { await viewModel.load() }
                        }
                        .buttonStyle(.borderedProminent)
                        .tint(Color.claudeCrail)
                    }
                } else if viewModel.cafes.isEmpty {
                    VStack(spacing: 16) {
                        Spacer()
                        Image(systemName: "storefront")
                            .font(.system(size: 48))
                            .foregroundStyle(Color.claudeSubtle)
                        Text("No Cafes")
                            .font(.title2).bold()
                            .foregroundStyle(Color.claudeInk)
                        Text("You have no registered venues yet.")
                            .foregroundStyle(Color.claudeSubtle)
                        Button("Register Your First Venue") {
                            navigationState.cafeManagementPath.append(.createCafe)
                        }
                        .buttonStyle(.borderedProminent)
                        .tint(Color.claudeInk)
                        Spacer()
                    }
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
                } else {
                    List(viewModel.cafes) { cafe in
                        NavigationLink(value: CafeManagementDestination.cafeOwnerDetail(cafe)) {
                            Text(cafe.name)
                                .foregroundStyle(Color.claudeInk)
                        }
                    }
                    .listStyle(.insetGrouped)
                    .scrollContentBackground(.hidden)
                }
            }
            .navigationTitle("My Cafes")
            .background(Color.claudeBackground.ignoresSafeArea())
            .toolbar {
                ToolbarItem(placement: .navigationBarTrailing) {
                    Button {
                        navigationState.cafeManagementPath.append(.createCafe)
                    } label: {
                        Image(systemName: "plus")
                            .foregroundStyle(Color.claudeInk)
                    }
                }
            }
            .navigationDestination(for: CafeManagementDestination.self) { destination in
                switch destination {
                case .cafeOwnerDetail(let cafe):
                    CafeOwnerDetailView(cafe: cafe)
                case .createCafe:
                    CreateCafeView { cafe in
                        navigationState.cafeManagementPath = [.cafeOwnerDetail(cafe)]
                        Task { await viewModel.load() }
                    }
                case .cafeDetailOwner(let cafe):
                    CafeDetailView(
                        cafe: cafe,
                        loyaltyVM: LoyaltyCardViewModel(),
                        reviewVM: ReviewViewModel(),
                        isOwner: true,
                        onCafeSaved: { _ in
                            Task { await viewModel.load() }
                        }
                    )
                }
            }
        }
        .task { await viewModel.load() }
    }
}

#Preview("Loaded") {
    let mockAPI = MockAPIClient(getStub: { url in
        try JSONEncoder.api.encode([PreviewMocks.sampleCafe])
    })
    CafeManagementView(apiClient: mockAPI)
        .environment(AppNavigationState())
}

#Preview("Error") {
    let mockAPI = MockAPIClient(getStub: { _ in
        throw URLError(.notConnectedToInternet)
    })
    CafeManagementView(apiClient: mockAPI)
        .environment(AppNavigationState())
}

#Preview("Error — Dark") {
    let mockAPI = MockAPIClient(getStub: { _ in
        throw URLError(.notConnectedToInternet)
    })
    CafeManagementView(apiClient: mockAPI)
        .environment(AppNavigationState())
        .preferredColorScheme(.dark)
}
