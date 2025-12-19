import SwiftUI

struct ProfileView: View {
    var body: some View {
        VStack {
            Image(systemName: "person.circle")
                .font(.largeTitle)
                .padding(.top, 40)
            Text("Profile")
                .font(.title2)
                .padding(.top, 8)
            Spacer()
        }
    }
}

#Preview {
    ProfileView()
}
