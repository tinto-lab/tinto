import SwiftUI

struct CardView: View {
    let title: String
    let subtitle: String?
    
    init(title: String, subtitle: String? = nil) {
        self.title = title
        self.subtitle = subtitle
    }
    
    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            Text(title)
                .font(.headline)
                .foregroundColor(.primary)
            
            if let subtitle = subtitle {
                Text(subtitle)
                    .font(.subheadline)
                    .foregroundColor(.secondary)
                    .lineLimit(2)
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding()
        .background(Color.claudeBackground)
        .cornerRadius(12)
        .shadow(color: Color.claudeInk.opacity(0.08), radius: 4, x: 0, y: 2)
    }
}

#Preview {
    VStack(spacing: 16) {
        CardView(title: "Sample Cafe", subtitle: "123 Main Street")
        CardView(title: "Another Cafe", subtitle: "456 Oak Avenue, Near the park with a longer address")
        CardView(title: "Simple Card")
    }
    .padding()
    .background(Color.claudeBackground)
}
