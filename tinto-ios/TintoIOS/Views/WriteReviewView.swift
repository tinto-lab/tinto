import SwiftUI

struct WriteReviewView: View {
    let vendorId: UUID
    let vendorName: String
    @Bindable var viewModel: ReviewViewModel
    @Environment(\.dismiss) private var dismiss
    @Environment(AuthTokenStore.self) private var authTokenStore

    @State private var selectedRating = 0
    @State private var comment = ""

    private var isSignedIn: Bool { authTokenStore.token != nil }

    var body: some View {
        VStack(alignment: .leading, spacing: 24) {
            Text("How was \(vendorName)?")
                .font(.title2)
                .bold()
                .padding(.horizontal)

            HStack(spacing: 12) {
                ForEach(1...5, id: \.self) { star in
                    Button {
                        selectedRating = star
                    } label: {
                        Image(systemName: star <= selectedRating ? "star.fill" : "star")
                            .font(.title)
                            .foregroundStyle(Color.claudeSubtle)
                    }
                    .buttonStyle(.plain)
                }
            }
            .padding(.horizontal)

            VStack(alignment: .leading, spacing: 8) {
                Text("Comment (optional)")
                    .font(.caption)
                    .foregroundStyle(.secondary)
                    .padding(.horizontal)

                TextEditor(text: $comment)
                    .frame(minHeight: 100)
                    .padding(8)
                    .background(Color.claudeSand)
                    .cornerRadius(10)
                    .padding(.horizontal)
            }

            Spacer()

            if !isSignedIn {
                Text("Sign in to write a review.")
                    .font(.caption)
                    .foregroundStyle(.secondary)
                    .frame(maxWidth: .infinity)
                    .padding(.horizontal)
            }

            Button {
                Task {
                    let success = await viewModel.submitReview(
                        vendorId: vendorId,
                        rating: selectedRating,
                        comment: comment.isEmpty ? nil : comment
                    )
                    if success { dismiss() }
                }
            } label: {
                Group {
                    if viewModel.isSubmitting {
                        ProgressView()
                    } else {
                        Text("Submit Review")
                    }
                }
                .frame(maxWidth: .infinity)
                .padding()
                .background(selectedRating == 0 || !isSignedIn ? Color.secondary.opacity(0.3) : Color.claudeInk)
                .foregroundStyle(.white)
                .cornerRadius(12)
            }
            .disabled(selectedRating == 0 || viewModel.isSubmitting || !isSignedIn)
            .padding(.horizontal)
            .padding(.bottom)
        }
        .padding(.top)
        .navigationTitle("Write a Review")
        .navigationBarTitleDisplayMode(.inline)
        .background(Color.claudeBackground.ignoresSafeArea())
    }
}

#Preview("Empty") {
    WriteReviewView(
        vendorId: UUID(),
        vendorName: "The Daily Grind",
        viewModel: ReviewViewModel()
    )
    .environment(AuthTokenStore.shared)
}

#Preview("Rating selected") {
    @Previewable @State var vm = ReviewViewModel()
    WriteReviewView(
        vendorId: UUID(),
        vendorName: "The Daily Grind",
        viewModel: vm
    )
    .environment(AuthTokenStore.shared)
}
