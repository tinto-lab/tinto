import SwiftUI

struct ScanView: View {
    @Binding var status: String
    let makeAPICall: () async -> Void

    var body: some View {
        VStack {
            CardView(title: "API Card") {
                // Empty action as in original
            }
            .padding()

            Text(status)
                .padding()

            Spacer()
        }
    }
}

#Preview {
    ScanView(status: .constant("Tap the card")) {
        // Dummy async closure
    }
}
