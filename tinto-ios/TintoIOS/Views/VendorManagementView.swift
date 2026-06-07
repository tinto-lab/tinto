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
                    ContentUnavailableView(error, systemImage: "exclamationmark.triangle")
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
            .navigationTitle("My Vendors")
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
                case .cafePreview(let vendor):
                    CafeDetailView(
                        cafe: vendor.toCafe(),
                        loyaltyVM: LoyaltyCardViewModel(),
                        reviewVM: ReviewViewModel(),
                        editAction: {
                            navigationState.vendorManagementPath.append(.editVendor(vendor))
                        }
                    )
                case .editVendor(let vendor):
                    CreateVendorView(existingVendor: vendor) { updatedVendor in
                        var path = navigationState.vendorManagementPath
                        path.removeLast(2)
                        if !path.isEmpty { path[path.count - 1] = .vendorDetail(updatedVendor) }
                        navigationState.vendorManagementPath = path
                        Task { await viewModel.load() }
                    }
                }
            }
        }
        .task { await viewModel.load() }
    }
}

#Preview {
    let mockAPI = MockAPIClient(getStub: { url in
        try JSONEncoder.api.encode([PreviewMocks.sampleVendor])
    })
    VendorManagementView(apiClient: mockAPI)
        .environment(AppNavigationState())
}
