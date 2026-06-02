import SwiftUI
import MapKit

struct CafeDetailView: View {
    let cafe: Cafe
    var showCelebration: Bool = false
    let loyaltyVM: LoyaltyCardViewModel
    let reviewVM: ReviewViewModel
    var editAction: (() -> Void)? = nil

    @State private var celebrationActive = false
    @State private var confettiID = UUID()
    @Environment(AuthTokenStore.self) private var authTokenStore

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

                // Action buttons — hidden in owner preview mode
                if editAction == nil {
                    HStack(spacing: 10) {
                        NavigationLink(value: ExploreDestination.writeReview(cafe)) {
                            Label("Write a Review", systemImage: "square.and.pencil")
                                .font(.subheadline)
                                .foregroundStyle(Color.claudeInk)
                                .padding(.horizontal, 12)
                                .padding(.vertical, 6)
                                .clipShape(Capsule())
                                .overlay(Capsule().stroke(Color.claudeSubtle.opacity(0.4), lineWidth: 1))
                        }
                        .buttonStyle(.plain)

                        if authTokenStore.token != nil {
                            NavigationLink(value: ExploreDestination.loyaltyCard(cafe)) {
                                Label("My Loyalty Card", systemImage: "creditcard")
                                    .font(.subheadline)
                                    .foregroundStyle(Color.claudeInk)
                                    .padding(.horizontal, 12)
                                    .padding(.vertical, 6)
                                    .clipShape(Capsule())
                                    .overlay(Capsule().stroke(Color.claudeSubtle.opacity(0.4), lineWidth: 1))
                                    .overlay(alignment: .topTrailing) {
                                        if loyaltyVM.cards.contains(where: { $0.status == .redeemable }) {
                                            Circle()
                                                .fill(Color.claudeCrail)
                                                .frame(width: 8, height: 8)
                                                .offset(x: 4, y: -4)
                                        }
                                    }
                            }
                            .buttonStyle(.plain)
                        }
                    }
                    .padding(.horizontal)
                }

                // Review summary row
                Group {
                    if editAction != nil {
                        reviewSummaryContent
                    } else {
                        NavigationLink(value: ExploreDestination.reviews(cafe)) {
                            reviewSummaryContent
                        }
                        .buttonStyle(.plain)
                    }
                }
                .padding(.horizontal)

                // Information Section
                VStack(alignment: .leading, spacing: 16) {
                    Text("Information")
                        .font(.title2)
                        .bold()
                        .padding(.horizontal)

                    VStack(spacing: 12) {
                        InfoRow(icon: "location.fill", title: "Address", value: cafe.address)

                        Divider().padding(.leading, 44)

                        InfoRow(icon: "flag.fill", title: "Country", value: cafe.country)

                        if let phoneNumber = cafe.phoneNumber {
                            Divider().padding(.leading, 44)
                            InfoRow(icon: "phone.fill", title: "Phone", value: phoneNumber) {
                                if let url = URL(string: "tel://\(phoneNumber)") {
                                    UIApplication.shared.open(url)
                                }
                            }
                        }

                        if let email = cafe.email {
                            Divider().padding(.leading, 44)
                            InfoRow(icon: "envelope.fill", title: "Email", value: email) {
                                if let url = URL(string: "mailto:\(email)") {
                                    UIApplication.shared.open(url)
                                }
                            }
                        }

                        if let instagramURL = cafe.instagramURL {
                            Divider().padding(.leading, 44)
                            InfoRow(icon: "camera.fill", title: "Instagram", value: instagramURL) {
                                if let url = URL(string: instagramURL) {
                                    UIApplication.shared.open(url)
                                }
                            }
                        }
                    }
                    .padding(.horizontal)
                }
                .padding(.vertical)

                // Map if location is available
                if let location = cafe.location {
                    Map(initialPosition: .region(MKCoordinateRegion(
                        center: CLLocationCoordinate2D(latitude: location.latitude, longitude: location.longitude),
                        span: MKCoordinateSpan(latitudeDelta: 0.01, longitudeDelta: 0.01))),
                        interactionModes: []
                    ) {
                        Marker(cafe.name, coordinate: CLLocationCoordinate2D(
                            latitude: location.latitude, longitude: location.longitude))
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
        .background(Color.claudeBackground.ignoresSafeArea())
        .toolbar {
            ToolbarItem(placement: .topBarTrailing) {
                if let editAction {
                    Button(action: editAction) {
                        Image(systemName: "pencil")
                    }
                } else {
                    Button {
                        shareContent()
                    } label: {
                        Image(systemName: "square.and.arrow.up")
                    }
                }
            }
        }
    }

    private var reviewSummaryContent: some View {
        let count = reviewVM.summary?.totalCount ?? 0
        let avgText = count > 0
            ? String(format: "%.1f", reviewVM.summary!.averageRating)
            : "-"
        return HStack(spacing: 0) {
            HStack(spacing: 6) {
                Image(systemName: "star")
                    .foregroundStyle(Color.claudeInk)
                Text(avgText)
                    .bold()
                    .foregroundStyle(Color.claudeInk)
            }
            .frame(maxWidth: .infinity)

            Rectangle()
                .frame(width: 1, height: 30)
                .foregroundStyle(.secondary.opacity(0.3))

            Text("\(count) \(count == 1 ? "review" : "reviews")")
                .foregroundStyle(Color.claudeSubtle)
                .frame(maxWidth: .infinity)
        }
        .font(.subheadline)
        .padding(.vertical, 12)
        .background(Color(.systemBackground))
        .cornerRadius(10)
    }

    private func shareContent() {
        var items: [Any] = [cafe.name]
        if let instagramURL = cafe.instagramURL { items.append(instagramURL) }
        let activityController = UIActivityViewController(activityItems: items, applicationActivities: nil)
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
        Button(action: { action?() }) {
            HStack(spacing: 16) {
                Image(systemName: icon)
                    .font(.title3)
                    .foregroundStyle(Color.claudeSubtle)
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

#Preview("Unauthenticated") {
    NavigationStack {
        CafeDetailView(
            cafe: Cafe(
                id: UUID(), name: "Sample Cafe", address: "123 Main Street, Downtown",
                country: "United States", instagramURL: "https://instagram.com/samplecafe",
                email: "hello@samplecafe.com", phoneNumber: "+1 234 567 8900",
                location: Cafe.Location(latitude: 37.7749, longitude: -122.4194)
            ),
            loyaltyVM: LoyaltyCardViewModel(),
            reviewVM: ReviewViewModel()
        )
    }
    .environment(AuthTokenStore.shared)
}

#Preview("Authenticated - Active Card") {
    AuthTokenStore.shared.token = "preview-token"
    return NavigationStack {
        CafeDetailView(
            cafe: Cafe(
                id: UUID(), name: "Sample Cafe", address: "123 Main Street, Downtown",
                country: "United States", instagramURL: "https://instagram.com/samplecafe",
                email: "hello@samplecafe.com", phoneNumber: "+1 234 567 8900",
                location: Cafe.Location(latitude: 37.7749, longitude: -122.4194)
            ),
            loyaltyVM: LoyaltyCardViewModel(),
            reviewVM: ReviewViewModel()
        )
    }
    .environment(AuthTokenStore.shared)
}
