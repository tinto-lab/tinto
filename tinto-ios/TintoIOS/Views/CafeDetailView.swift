import SwiftUI
import MapKit

struct CafeDetailView: View {
    let cafe: Cafe
    var showCelebration: Bool = false
    @State private var celebrationActive = false
    @State private var confettiID = UUID()
    @State private var loyaltyVM = LoyaltyCardViewModel()
    @State private var reviewVM = ReviewViewModel()
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 20) {
                // Header with cafe name
                Text(cafe.name)
                    .font(.largeTitle)
                    .bold()
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .padding(.horizontal)
                    .padding(.top)

                // Action buttons
                HStack(spacing: 10) {
                    NavigationLink {
                        WriteReviewView(vendorId: cafe.id, vendorName: cafe.name, viewModel: reviewVM)
                    } label: {
                        Label("Write a Review", systemImage: "square.and.pencil")
                            .font(.subheadline)
                            .foregroundStyle(Color.ghibliInk)
                            .padding(.horizontal, 12)
                            .padding(.vertical, 6)
                            .clipShape(Capsule())
                            .overlay(Capsule().stroke(Color.ghibliForest.opacity(0.4), lineWidth: 1))
                    }
                    .buttonStyle(.plain)

                    if AuthTokenStore.shared.token != nil {
                        NavigationLink {
                            LoyaltyCardView(vendorId: cafe.id, cafeName: cafe.name, viewModel: loyaltyVM)
                        } label: {
                            Label("My Loyalty Card", systemImage: "creditcard")
                                .font(.subheadline)
                                .foregroundStyle(Color.ghibliInk)
                                .padding(.horizontal, 12)
                                .padding(.vertical, 6)
                                .clipShape(Capsule())
                                .overlay(Capsule().stroke(Color.ghibliForest.opacity(0.4), lineWidth: 1))
                                .overlay(alignment: .topTrailing) {
                                    if loyaltyVM.cards.contains(where: { $0.status == .redeemable }) {
                                        Circle()
                                            .fill(Color.ghibliSky)
                                            .frame(width: 8, height: 8)
                                            .offset(x: 4, y: -4)
                                    }
                                }
                        }
                        .buttonStyle(.plain)
                    }
                }
                .padding(.horizontal)
                
                // Review summary row
                NavigationLink {
                    ReviewsView(cafe: cafe, viewModel: reviewVM)
                } label: {
                    let count = reviewVM.summary?.totalCount ?? 0
                    let avgText = count > 0
                        ? String(format: "%.1f", reviewVM.summary!.averageRating)
                        : "-"
                    HStack(spacing: 0) {
                        HStack(spacing: 6) {
                            Image(systemName: "star")
                                .foregroundStyle(Color.ghibliInk)
                            Text(avgText)
                                .bold()
                                .foregroundStyle(Color.ghibliInk)
                        }
                        .frame(maxWidth: .infinity)

                        Rectangle()
                            .frame(width: 1, height: 30)
                            .foregroundStyle(.secondary.opacity(0.3))

                        Text("\(count) \(count == 1 ? "review" : "reviews")")
                            .foregroundStyle(Color.ghibliSubtle)
                            .frame(maxWidth: .infinity)
                    }
                    .font(.subheadline)
                    .padding(.vertical, 12)
                    .background(Color(.systemBackground))
                    .cornerRadius(10)
                }
                .buttonStyle(.plain)
                .padding(.horizontal)

                // Information Section
                VStack(alignment: .leading, spacing: 16) {
                    Text("Information")
                        .font(.title2)
                        .bold()
                        .padding(.horizontal)
                    
                    VStack(spacing: 12) {
                        // Address
                        InfoRow(
                            icon: "location.fill",
                            title: "Address",
                            value: cafe.address
                        )

                        Divider()
                            .padding(.leading, 44)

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
                
                Spacer()
            }
        }
        .task(id: cafe.id) {
            await loyaltyVM.load(vendorId: cafe.id, statuses: ["active", "redeemable"])
            await reviewVM.fetchSummary(vendorId: cafe.id)
        }
        .onChange(of: showCelebration) { _, newValue in
            if newValue { Task { await loyaltyVM.load(vendorId: cafe.id, statuses: ["active", "redeemable"]) } }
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
                    .foregroundStyle(Color.ghibliSky)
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

#Preview("Unauthencated") {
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

#Preview("Authenticated - Active Card") {
    AuthTokenStore.shared.token = "preview-token"
    return NavigationStack {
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
