import SwiftUI

struct ReviewsView: View {
    let cafe: Cafe
    @Bindable var viewModel: ReviewViewModel

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 0) {
                    if let summary = viewModel.summary, summary.totalCount > 0 {
                        HStack(spacing: 8) {
                            Image(systemName: "star.fill")
                                .foregroundStyle(Color.claudeSubtle)
                                .font(.largeTitle)
                            VStack(alignment: .leading, spacing: 2) {
                                Text(String(format: "%.1f", summary.averageRating))
                                    .font(.largeTitle)
                                    .bold()
                                Text("\(summary.totalCount) reviews")
                                    .font(.subheadline)
                                    .foregroundStyle(.secondary)
                            }
                        }
                        .padding()
                    }

                    if viewModel.isLoading {
                        ProgressView()
                            .frame(maxWidth: .infinity)
                            .padding(.top, 40)
                    } else if viewModel.reviews.isEmpty {
                        Text("No reviews yet. Be the first!")
                            .font(.subheadline)
                            .foregroundStyle(.secondary)
                            .frame(maxWidth: .infinity)
                            .padding(.top, 40)
                    } else {
                        LazyVStack(spacing: 0) {
                            ForEach(viewModel.reviews) { review in
                                ReviewRow(review: review, onReported: {
                                    Task {
                                        await viewModel.fetchReviews(cafeId: cafe.id)
                                        await viewModel.fetchSummary(cafeId: cafe.id)
                                    }
                                })
                                Divider()
                                    .padding(.leading)
                            }
                        }
                    }
                }
            }
            .navigationTitle(cafe.name)
            .navigationBarTitleDisplayMode(.inline)
            .background(Color.claudeBackground.ignoresSafeArea())
            .task {
                await viewModel.fetchReviews(cafeId: cafe.id)
            }
    }
}

private struct ReviewRow: View {
    let review: Review
    var onReported: () -> Void = {}

    @Environment(AuthTokenStore.self) private var authTokenStore
    @State private var showReport = false

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            HStack {
                Text(review.reviewerName)
                    .font(.subheadline)
                    .bold()
                Spacer()
                Text(review.createdAt, style: .date)
                    .font(.caption)
                    .foregroundStyle(.secondary)
                if authTokenStore.token != nil {
                    Menu {
                        Button(role: .destructive) {
                            showReport = true
                        } label: {
                            Label("Report", systemImage: "flag")
                        }
                    } label: {
                        Image(systemName: "ellipsis")
                            .font(.caption)
                            .foregroundStyle(Color.claudeSubtle)
                            .padding(.leading, 6)
                            .contentShape(Rectangle())
                    }
                }
            }

            HStack(spacing: 2) {
                ForEach(1...5, id: \.self) { star in
                    Image(systemName: star <= review.rating ? "star.fill" : "star")
                        .font(.caption)
                        .foregroundStyle(Color.claudeSubtle)
                }
            }

            if let comment = review.comment {
                Text(comment)
                    .font(.subheadline)
                    .foregroundStyle(.secondary)
            }
        }
        .sheet(isPresented: $showReport) {
            ReportContentView(contentType: .review, contentId: review.id, onReported: onReported)
        }
    }
}

#Preview {
    let mockAPI = MockAPIClient(getStub: { url in
        if url.absoluteString.contains("/reviews/summary") {
            return try JSONEncoder.api.encode(PreviewMocks.sampleReviewSummary)
        } else {
            return try JSONEncoder.api.encode(PreviewMocks.sampleReviews)
        }
    })
    let reviewVM = ReviewViewModel(apiClient: mockAPI)
    
    NavigationStack {
        ReviewsView(
            cafe: PreviewMocks.sampleCafe,
            viewModel: reviewVM
        )
    }
    .environment(AuthTokenStore.shared)
}
