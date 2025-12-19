import SwiftUI

struct CardView: View {
    var title: String
    var action: () -> Void

    var body: some View {
        VStack {
            Text(title)
                .font(.headline)
        }
        .frame(minWidth: 0, maxWidth: .infinity, minHeight: 100)
        .padding()
        .background(Color.gray.opacity(0.2))
        .cornerRadius(10)
        .onTapGesture(perform: action)
    }
}
