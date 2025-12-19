import SwiftUI

struct ExploreView: View {
    @Binding var cafes: [Cafe]
    @Binding var isLoadingCafes: Bool
    @Binding var cafesError: String?
    let makeAPICall: () async -> Void
    let loadCafes: () async -> Void

    var body: some View {
        VStack {
            HStack {
                Image(systemName: "globe")
                Text("Explore")
                    .font(.title)
                    .bold()
                Spacer()
            }
            .padding()

            ScrollView {
                if isLoadingCafes {
                    ProgressView()
                        .frame(maxWidth: .infinity, maxHeight: .infinity)
                } else if let error = cafesError {
                    Text(error)
                        .foregroundColor(.red)
                        .frame(maxWidth: .infinity, maxHeight: .infinity)
                } else if cafes.isEmpty {
                    Text("No cafes found.")
                        .frame(maxWidth: .infinity, maxHeight: .infinity)
                } else {
                    LazyVStack {
                        ForEach(cafes) { cafe in
                            CardView(title: cafe.name) {}
                                .onTapGesture {
                                    Task {
                                        await makeAPICall()
                                    }
                                }
                        }
                    }
                    .padding()
                }
            }
        }
        .task {
            if cafes.isEmpty && !isLoadingCafes {
                await loadCafes()
            }
        }
    }
}

#Preview {
    @Previewable @State var cafes: [Cafe] = []
    @Previewable @State var isLoadingCafes = false
    @Previewable @State var cafesError: String? = nil

    ExploreView(
        cafes: $cafes,
        isLoadingCafes: $isLoadingCafes,
        cafesError: $cafesError,
        makeAPICall: { },
        loadCafes: { }
    )
}
