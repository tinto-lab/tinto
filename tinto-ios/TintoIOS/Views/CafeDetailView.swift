import SwiftUI
import MapKit

struct CafeDetailView: View {
    let cafe: Cafe
    var showCelebration: Bool = false
    @State private var celebrationActive = false
    @State private var confettiID = UUID()
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 20) {
                // Header with cafe name
                VStack(alignment: .leading, spacing: 8) {
                    Text(cafe.name)
                        .font(.largeTitle)
                        .bold()
                    
                    Label(cafe.address, systemImage: "location.fill")
                        .font(.subheadline)
                        .foregroundStyle(.secondary)
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                .padding(.horizontal)
                .padding(.top)
                
                // Map if location is available
                if let location = cafe.location {
                    Map(initialPosition: .region(MKCoordinateRegion(
                        center: CLLocationCoordinate2D(
                            latitude: location.latitude,
                            longitude: location.longitude
                        ),
                        span: MKCoordinateSpan(latitudeDelta: 0.01, longitudeDelta: 0.01))),
                        interactionModes: []
                    ) {
                        Marker(cafe.name, coordinate: CLLocationCoordinate2D(
                            latitude: location.latitude,
                            longitude: location.longitude
                        ))
                    }
                    .frame(height: 250)
                    .cornerRadius(12)
                    .padding(.horizontal)
                }
                
                // Information Section
                VStack(alignment: .leading, spacing: 16) {
                    Text("Information")
                        .font(.title2)
                        .bold()
                        .padding(.horizontal)
                    
                    VStack(spacing: 12) {
                        // Country
                        InfoRow(
                            icon: "flag.fill",
                            title: "Country",
                            value: cafe.country
                        )
                        
                        Divider()
                            .padding(.leading, 44)
                        
                        // Phone Number
                        if let phoneNumber = cafe.phoneNumber {
                            InfoRow(
                                icon: "phone.fill",
                                title: "Phone",
                                value: phoneNumber,
                                action: {
                                    if let url = URL(string: "tel://\(phoneNumber)") {
                                        UIApplication.shared.open(url)
                                    }
                                }
                            )
                            
                            Divider()
                                .padding(.leading, 44)
                        }
                        
                        // Email
                        if let email = cafe.email {
                            InfoRow(
                                icon: "envelope.fill",
                                title: "Email",
                                value: email,
                                action: {
                                    if let url = URL(string: "mailto:\(email)") {
                                        UIApplication.shared.open(url)
                                    }
                                }
                            )
                            
                            Divider()
                                .padding(.leading, 44)
                        }
                        
                        // Instagram
                        if let instagramURL = cafe.instagramURL {
                            InfoRow(
                                icon: "camera.fill",
                                title: "Instagram",
                                value: instagramURL,
                                action: {
                                    if let url = URL(string: instagramURL) {
                                        UIApplication.shared.open(url)
                                    }
                                }
                            )
                        }
                    }
                    .padding(.horizontal)
                }
                .padding(.vertical)
                
                Spacer()
            }
        }
        .overlay(alignment: .top) {
            if celebrationActive {
                ConfettiView()
                    .id(confettiID)
                    .ignoresSafeArea()
                    .allowsHitTesting(false)
            }
        }
        .onAppear {
            if showCelebration {
                confettiID = UUID()
                celebrationActive = true
            }
        }
        .onDisappear {
            celebrationActive = false
        }
        .navigationTitle("Cafe Details")
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItem(placement: .topBarTrailing) {
                Button {
                    // Share functionality
                    shareContent()
                } label: {
                    Image(systemName: "square.and.arrow.up")
                }
            }
        }
    }
    
    private func shareContent() {
        var items: [Any] = [cafe.name]
        
        if let instagramURL = cafe.instagramURL {
            items.append(instagramURL)
        }
        
        let activityController = UIActivityViewController(
            activityItems: items,
            applicationActivities: nil
        )
        
        if let windowScene = UIApplication.shared.connectedScenes.first as? UIWindowScene,
           let rootViewController = windowScene.windows.first?.rootViewController {
            rootViewController.present(activityController, animated: true)
        }
    }
}

struct InfoRow: View {
    let icon: String
    let title: String
    let value: String
    var action: (() -> Void)? = nil
    
    var body: some View {
        Button(action: {
            action?()
        }) {
            HStack(spacing: 16) {
                Image(systemName: icon)
                    .font(.title3)
                    .foregroundStyle(.blue)
                    .frame(width: 28)
                
                VStack(alignment: .leading, spacing: 4) {
                    Text(title)
                        .font(.caption)
                        .foregroundStyle(.secondary)
                    
                    Text(value)
                        .font(.body)
                        .foregroundStyle(.primary)
                }
                
                Spacer()
                
                if action != nil {
                    Image(systemName: "chevron.right")
                        .font(.caption)
                        .foregroundStyle(.secondary)
                }
            }
        }
        .buttonStyle(.plain)
        .disabled(action == nil)
    }
}

#Preview {
    NavigationStack {
        CafeDetailView(cafe: Cafe(
            id: UUID(),
            name: "Sample Cafe",
            address: "123 Main Street, Downtown",
            country: "United States",
            instagramURL: "https://instagram.com/samplecafe",
            email: "hello@samplecafe.com",
            phoneNumber: "+1 234 567 8900",
            location: Cafe.Location(latitude: 37.7749, longitude: -122.4194)
        ))
    }
}
