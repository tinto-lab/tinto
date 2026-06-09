import SwiftUI

struct VendorManagementView: View {
    @Environment(AppNavigationState.self) private var navigationState
    @State private var viewModel: VendorManagementViewModel

    init(apiClient: APIClientProtocol = APIClient.shared) {
        self._viewModel = State(initialValue: VendorManagementViewModel(apiClient: apiClient))
    }

    var body: some View {
        @Bindable var navigationState = navigationState
        NavigationStack(path: $navigationState.vendorManagementPath) {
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
                } else if viewModel.vendors.isEmpty {
                    VStack(spacing: 16) {
                        Spacer()
                        Image(systemName: "storefront")
                            .font(.system(size: 48))
                            .foregroundStyle(Color.claudeSubtle)
                        Text("No Vendors")
                            .font(.title2).bold()
                            .foregroundStyle(Color.claudeInk)
                        Text("You have no registered venues yet.")
                            .foregroundStyle(Color.claudeSubtle)
                        Button("Register Your First Venue") {
                            navigationState.vendorManagementPath.append(.createVendor)
                        }
                        .buttonStyle(.borderedProminent)
                        .tint(Color.claudeInk)
                        Spacer()
                    }
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
                } else {
                    List(viewModel.vendors) { vendor in
                        NavigationLink(value: VendorManagementDestination.vendorDetail(vendor)) {
                            Text(vendor.name)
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
                        navigationState.vendorManagementPath.append(.createVendor)
                    } label: {
                        Image(systemName: "plus")
                            .foregroundStyle(Color.claudeInk)
                    }
                }
            }
            .navigationDestination(for: VendorManagementDestination.self) { destination in
                switch destination {
                case .vendorDetail(let vendor):
                    VendorDetailView(vendor: vendor)
                case .createVendor:
                    CreateVendorView { vendor in
                        navigationState.vendorManagementPath = [.vendorDetail(vendor)]
                        Task { await viewModel.load() }
                    }
                case .cafeDetailOwner(let vendor):
                    CafeDetailView(
                        cafe: vendor.toCafe(),
                        loyaltyVM: LoyaltyCardViewModel(),
                        reviewVM: ReviewViewModel(),
                        isOwner: true,
                        onVendorSaved: { _ in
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
        try JSONEncoder.api.encode([PreviewMocks.sampleVendor])
    })
    VendorManagementView(apiClient: mockAPI)
        .environment(AppNavigationState())
}

#Preview("Error") {
    let mockAPI = MockAPIClient(getStub: { _ in
        throw URLError(.notConnectedToInternet)
    })
    VendorManagementView(apiClient: mockAPI)
        .environment(AppNavigationState())
}

#Preview("Error — Dark") {
    let mockAPI = MockAPIClient(getStub: { _ in
        throw URLError(.notConnectedToInternet)
    })
    VendorManagementView(apiClient: mockAPI)
        .environment(AppNavigationState())
        .preferredColorScheme(.dark)
}
