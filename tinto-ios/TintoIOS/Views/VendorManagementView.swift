import SwiftUI

struct VendorManagementView: View {
    @Environment(AppNavigationState.self) private var navigationState
    @State private var viewModel = VendorManagementViewModel()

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
                    ContentUnavailableView("No Vendors", systemImage: "storefront", description: Text("You have no registered venues yet."))
                } else {
                    List(viewModel.vendors) { vendor in
                        NavigationLink(value: VendorManagementDestination.vendorDetail(vendor)) {
                            Text(vendor.name)
                                .foregroundStyle(Color.ghibliInk)
                        }
                    }
                    .listStyle(.insetGrouped)
                    .scrollContentBackground(.hidden)
                    .background(Color.ghibliBackground)
                }
            }
            .navigationTitle("My Vendors")
            .navigationDestination(for: VendorManagementDestination.self) { destination in
                switch destination {
                case .vendorDetail(let vendor):
                    VendorDetailView(vendor: vendor)
                }
            }
        }
        .task { await viewModel.load() }
    }
}
