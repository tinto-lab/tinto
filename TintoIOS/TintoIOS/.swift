import SwiftUI

struct CardView: View {
    var title: String
    var subtitle: String? = nil

    var body: some View {
        VStack {
            Text(title)
                .font(.headline)
            if let subtitle = subtitle {
                Text(subtitle)
                    .font(.subheadline)
                    .foregroundColor(.secondary)
            }
        }
        .frame(minWidth: 0, maxWidth: .infinity, minHeight: 100)
        .padding()
        .background(Color.gray.opacity(0.2))
        .cornerRadius(10)
    }
}

#Preview {
    CardView(
        title: "Sample Cafe",
        subtitle: "123 Main St, City",
    )
}
