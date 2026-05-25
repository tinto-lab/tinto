import SwiftUI
import CoreLocation

struct ExploreView: View {
    @State var viewModel = ExploreViewModel()
    let userLocation: CLLocationCoordinate2D?

    var body: some View {
        NavigationStack {
            VStack {
                HStack {
                    Image(systemName: "globe")
                    Text("Explore")
                        .font(.title)
                        .bold()
                    Spacer()
                }
                .padding()

                HStack {
                    Image(systemName: "magnifyingglass")
                        .foregroundColor(.gray)
                    TextField("Search cafes...", text: $viewModel.searchText)
                        .textFieldStyle(.plain)

                    if !viewModel.searchText.isEmpty {
                        Button(action: {
                            viewModel.searchText = ""
                        }) {
                            Image(systemName: "xmark.circle.fill")
                                .foregroundColor(.gray)
                        }
                    }
                }
                .padding(10)
                .background(Color(.systemGray6))
                .cornerRadius(10)
                .padding(.horizontal)

                ScrollView {
                    if viewModel.isLoadingCafes {
                        Spacer()
                        Text("Looking cafes...")
                        Spacer()
                    } else if let error = viewModel.cafesError {
                        Spacer()
                        Text(error).foregroundColor(.red)
                        Spacer()
                    } else if viewModel.cafes.isEmpty {
                        Spacer()
                        Text(viewModel.searchText.isEmpty ? "No cafes found." : "No cafes match your search.")
                        Spacer()
                    } else {
                        LazyVStack {
                            ForEach(viewModel.cafes) { cafe in
                                NavigationLink(destination: CafeDetailView(cafe: cafe)) {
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
            .task {
                if viewModel.cafes.isEmpty && !viewModel.isLoadingCafes {
                    await viewModel.loadCafes()
                }
            }
        }
    }
}

#Preview {
    @Previewable let userLocation: CLLocationCoordinate2D? = nil

    ExploreView(userLocation: userLocation)
}
