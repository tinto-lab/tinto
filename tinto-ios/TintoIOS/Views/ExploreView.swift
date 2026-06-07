import SwiftUI
import CoreLocation

struct ExploreView: View {
    @State var viewModel: ExploreViewModel
    @State private var vmStore = CafeVMStore()
    @Environment(AppNavigationState.self) private var navigationState
    let userLocation: CLLocationCoordinate2D?

    init(userLocation: CLLocationCoordinate2D?, apiClient: APIClientProtocol = APIClient.shared) {
        self.userLocation = userLocation
        self._viewModel = State(initialValue: ExploreViewModel(apiClient: apiClient))
    }

    var body: some View {
        @Bindable var navigationState = navigationState
        NavigationStack(path: $navigationState.explorePath) {
            VStack {
                HStack {
                    Image(systemName: "magnifyingglass")
                        .foregroundColor(.claudeSubtle)
                    TextField("Search cafes...", text: $viewModel.searchText)
                        .textFieldStyle(.plain)

                    if !viewModel.searchText.isEmpty {
                        Button(action: {
                            viewModel.searchText = ""
                        }) {
                            Image(systemName: "xmark.circle.fill")
                                .foregroundColor(.claudeSubtle)
                        }
                    }
                }
                .padding(10)
                .background(Color.claudeSand)
                .cornerRadius(10)
                .padding(.horizontal)

                ScrollView {
                    if viewModel.isLoadingCafes {
                        Spacer()
                        Text("Looking cafes...")
                        Spacer()
                    } else if let error = viewModel.cafesError {
                        Spacer()
                        Text(error).foregroundColor(.secondary)
                        Spacer()
                    } else if viewModel.cafes.isEmpty {
                        Spacer()
                        Text(viewModel.searchText.isEmpty ? "No cafes found." : "No cafes match your search.")
                        Spacer()
                    } else {
                        LazyVStack {
                            ForEach(viewModel.cafes) { cafe in
                                NavigationLink(value: ExploreDestination.cafe(cafe)) {
                                    CardView(title: cafe.name, subtitle: cafe.address)
                                }
                                .buttonStyle(.plain)
                            }
                        }
                        .padding()
                    }
                }
                .refreshable {
                    await viewModel.loadCafes()
                }
            }
            .navigationDestination(for: ExploreDestination.self) { destination in
                switch destination {
                case .cafe(let cafe):
                    CafeDetailView(cafe: cafe, loyaltyVM: vmStore.loyaltyVM(for: cafe.id), reviewVM: vmStore.reviewVM(for: cafe.id))
                case .cafeAfterCheckIn(let cafe):
                    CafeDetailView(cafe: cafe, showCelebration: true, loyaltyVM: vmStore.loyaltyVM(for: cafe.id), reviewVM: vmStore.reviewVM(for: cafe.id))
                case .reviews(let cafe):
                    ReviewsView(cafe: cafe, viewModel: vmStore.reviewVM(for: cafe.id))
                case .loyaltyCard(let cafe):
                    LoyaltyCardView(vendorId: cafe.id, cafeName: cafe.name, viewModel: vmStore.loyaltyVM(for: cafe.id))
                case .writeReview(let cafe):
                    WriteReviewView(vendorId: cafe.id, vendorName: cafe.name, viewModel: vmStore.reviewVM(for: cafe.id))
                }
            }
            .navigationTitle("Explore")
            .background(Color.claudeBackground.ignoresSafeArea())
            .task {
                if viewModel.cafes.isEmpty && !viewModel.isLoadingCafes {
                    await viewModel.loadCafes()
                }
            }
        }
    }
}

#Preview {
    let mockAPI = MockAPIClient(getStub: { url in
        try JSONEncoder.api.encode([PreviewMocks.sampleCafe])
    })
    ExploreView(userLocation: nil, apiClient: mockAPI)
        .environment(AppNavigationState())
        .environment(AuthTokenStore.shared)
}
