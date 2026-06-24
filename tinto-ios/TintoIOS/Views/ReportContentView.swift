import SwiftUI

/// A sheet that lets a signed-in user report a review or photo as objectionable.
struct ReportContentView: View {
    let contentType: ReportableType
    let contentId: UUID
    /// Called after a report is submitted successfully (e.g. to refresh the list,
    /// since reported content is hidden immediately).
    var onReported: () -> Void = {}

    @Environment(\.dismiss) private var dismiss
    @State private var reason: ReportReason = .spam
    @State private var details: String = ""
    @State private var viewModel = ReportViewModel()

    private var contentNoun: String {
        contentType == .review ? "review" : "photo"
    }

    var body: some View {
        NavigationStack {
            Form {
                Section {
                    Picker("Reason", selection: $reason) {
                        ForEach(ReportReason.allCases) { reason in
                            Text(reason.label).tag(reason)
                        }
                    }
                } header: {
                    Text("Why are you reporting this \(contentNoun)?")
                }

                Section {
                    TextField("Add details (optional)", text: $details, axis: .vertical)
                        .lineLimit(3...6)
                }

                if let error = viewModel.error {
                    Section {
                        Text(error)
                            .font(.footnote)
                            .foregroundStyle(Color.claudeCrail)
                    }
                }
            }
            .scrollContentBackground(.hidden)
            .background(Color.claudeBackground.ignoresSafeArea())
            .navigationTitle("Report \(contentNoun)")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel") { dismiss() }
                }
                ToolbarItem(placement: .confirmationAction) {
                    if viewModel.isSubmitting {
                        ProgressView()
                    } else {
                        Button("Submit") {
                            Task {
                                let ok = await viewModel.submit(
                                    type: contentType, contentId: contentId, reason: reason, details: details
                                )
                                if ok {
                                    onReported()
                                    dismiss()
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
