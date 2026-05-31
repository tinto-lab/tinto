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
                    VStack(spacing: 16) {
                        Spacer()
                        Image(systemName: "storefront")
                            .font(.system(size: 48))
                            .foregroundStyle(Color.ghibliSubtle)
                        Text("No Vendors")
                            .font(.title2).bold()
                            .foregroundStyle(Color.ghibliInk)
                        Text("You have no registered venues yet.")
                            .foregroundStyle(Color.ghibliSubtle)
                        Button("Register Your First Venue") {
                            navigationState.vendorManagementPath.append(.createVendor)
                        }
                        .buttonStyle(.borderedProminent)
                        .tint(Color.ghibliInk)
                        Spacer()
                    }
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
                } else {
                    List(viewModel.vendors) { vendor in
                        NavigationLink(value: VendorManagementDestination.vendorDetail(vendor)) {
                            Text(vendor.name)
                                .foregroundStyle(Color.ghibliInk)
                        }
                    }
                    .listStyle(.insetGrouped)
                    .scrollContentBackground(.hidden)
                }
            }
            .navigationTitle("My Vendors")
            .background(Color.ghibliBackground.ignoresSafeArea())
            .toolbar {
                ToolbarItem(placement: .navigationBarTrailing) {
                    Button {
                        navigationState.vendorManagementPath.append(.createVendor)
                    } label: {
                        Image(systemName: "plus")
                            .foregroundStyle(Color.ghibliInk)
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
                }
            }
        }
        .task { await viewModel.load() }
    }
}
