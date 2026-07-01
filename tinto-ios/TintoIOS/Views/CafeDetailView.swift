import SwiftUI
import MapKit

struct CafeDetailView: View {
    @State private var cafe: Cafe
    var showCelebration: Bool = false
    let loyaltyVM: LoyaltyCardViewModel
    let reviewVM: ReviewViewModel
    let isOwner: Bool
    var onCafeSaved: ((Cafe) -> Void)? = nil

    @State private var celebrationActive = false
    @State private var confettiID = UUID()
    @State private var photoVM: CafePhotoViewModel
    @Environment(AuthTokenStore.self) private var authTokenStore

    // Edit mode state
    @State private var isEditing = false
    @State private var editAddress: String
    @State private var editEmail: String
    @State private var editPhone: String
    @State private var editInstagram: String
    @State private var isSaving = false
    @State private var saveError: String?
    @State private var showToast = false

    private let apiClient: APIClientProtocol

    private var hasChanges: Bool {
        editAddress != cafe.address ||
        editEmail != (cafe.email ?? "") ||
        editPhone != (cafe.phoneNumber ?? "") ||
        editInstagram != (cafe.instagramURL ?? "")
    }

    init(cafe: Cafe, showCelebration: Bool = false, loyaltyVM: LoyaltyCardViewModel, reviewVM: ReviewViewModel, isOwner: Bool = false, onCafeSaved: ((Cafe) -> Void)? = nil, apiClient: APIClientProtocol = APIClient.shared) {
        self._cafe = State(initialValue: cafe)
        self.showCelebration = showCelebration
        self.loyaltyVM = loyaltyVM
        self.reviewVM = reviewVM
        self.isOwner = isOwner
        self.onCafeSaved = onCafeSaved
        self.apiClient = apiClient
        self._photoVM = State(initialValue: CafePhotoViewModel(cafeId: cafe.id, apiClient: apiClient))
        self._editAddress = State(initialValue: cafe.address)
        self._editEmail = State(initialValue: cafe.email ?? "")
        self._editPhone = State(initialValue: cafe.phoneNumber ?? "")
        self._editInstagram = State(initialValue: cafe.instagramURL ?? "")
    }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 20) {
                // Photo section
                if isOwner && isEditing {
                    PhotoEditSlotsView(vm: photoVM)
                        .padding(.top, 8)
                } else {
                    PhotoCarouselView(photos: photoVM.photos, onReported: {
                        Task { await photoVM.load() }
                    })
                }

                // Cafe name
                Text(cafe.name)
                    .font(.largeTitle)
                    .bold()
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .padding(.horizontal)
                    .padding(.top)

                // Action buttons — hidden for owner
                if !isOwner {
                    HStack(spacing: 10) {
                        if authTokenStore.token != nil {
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
                        } else {
                            Label("Sign in to review", systemImage: "square.and.pencil")
                                .font(.subheadline)
                                .foregroundStyle(Color.claudeSubtle.opacity(0.5))
                                .padding(.horizontal, 12)
                                .padding(.vertical, 6)
                                .clipShape(Capsule())
                                .overlay(Capsule().stroke(Color.claudeSubtle.opacity(0.2), lineWidth: 1))
                                .accessibilityLabel("Sign in to write a review")
                        }

                        if cafe.hasActiveLoyaltyProgram {
                            if authTokenStore.token != nil {
                                NavigationLink(value: ExploreDestination.loyaltyCard(cafe)) {
                                    Label("My Loyalty Card", systemImage: "creditcard.rewards")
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
                            } else {
                                Label("Sign in for loyalty card", systemImage: "creditcard.rewards")
                                    .font(.subheadline)
                                    .foregroundStyle(Color.claudeSubtle.opacity(0.5))
                                    .padding(.horizontal, 12)
                                    .padding(.vertical, 6)
                                    .clipShape(Capsule())
                                    .overlay(Capsule().stroke(Color.claudeSubtle.opacity(0.2), lineWidth: 1))
                                    .accessibilityLabel("Sign in to view your loyalty card")
                            }
                        }
                    }
                    .padding(.horizontal)
                }

                // Review summary row
                Group {
                    if isOwner {
                        ReviewSummaryRow(reviewVM: reviewVM)
                    } else {
                        NavigationLink(value: ExploreDestination.reviews(cafe)) {
                            ReviewSummaryRow(reviewVM: reviewVM)
                        }
                        .buttonStyle(.plain)
                    }
                }
                .padding(.horizontal)

                // Information Section
                VStack(alignment: .leading, spacing: 16) {
                    Text("About")
                        .font(.title2)
                        .bold()
                        .padding(.horizontal)

                    VStack(spacing: 12) {
                        if isEditing {
                            editableInfoRow(icon: "location.fill", title: "Address", text: $editAddress, placeholder: "Street address")
                            Divider().padding(.leading, 44)
                            InfoRow(icon: "flag.fill", title: "Country", value: cafe.country)
                            Divider().padding(.leading, 44)
                            editableInfoRow(icon: "phone.fill", title: "Phone", text: $editPhone, placeholder: "Phone number")
                            Divider().padding(.leading, 44)
                            editableInfoRow(icon: "envelope.fill", title: "Email", text: $editEmail, placeholder: "Email address")
                            Divider().padding(.leading, 44)
                            editableInfoRow(icon: "camera.fill", title: "Instagram", text: $editInstagram, placeholder: "Instagram URL")
                        } else {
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
                    }
                    .padding(.horizontal)
                }
                .padding(.vertical)

                // Map — extracted into a child view with plain value inputs so
                // SwiftUI can skip re-rendering it while typing in edit mode.
                CafeMapSection(
                    name: cafe.name,
                    latitude: cafe.location.latitude,
                    longitude: cafe.location.longitude
                )

                Spacer()
            }
        }
        .task(id: cafe.id) {
            await loyaltyVM.load(cafeId: cafe.id, statuses: ["active", "redeemable"])
            await reviewVM.fetchSummary(cafeId: cafe.id)
            await photoVM.load()
        }
        .onChange(of: showCelebration) { _, newValue in
            if newValue { Task { await loyaltyVM.load(cafeId: cafe.id, statuses: ["active", "redeemable"]) } }
        }
        .overlay(alignment: .top) {
            if celebrationActive {
                ConfettiView()
                    .id(confettiID)
                    .ignoresSafeArea()
                    .allowsHitTesting(false)
            }
        }
        .overlay(alignment: .bottom) {
            if showToast {
                Text("Saved")
                    .font(.subheadline).fontWeight(.medium)
                    .foregroundStyle(.white)
                    .padding(.horizontal, 20)
                    .padding(.vertical, 10)
                    .background(Color.claudeInk.opacity(0.85))
                    .clipShape(Capsule())
                    .padding(.bottom, 32)
                    .transition(.move(edge: .bottom).combined(with: .opacity))
            }
        }
        .animation(.easeInOut(duration: 0.25), value: showToast)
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
        .navigationBarBackButtonHidden(isEditing)
        .background(Color.claudeBackground.ignoresSafeArea())
        .alert("Photo Error", isPresented: Binding(
            get: { photoVM.error != nil },
            set: { if !$0 { photoVM.error = nil } }
        )) {
            Button("OK") { photoVM.error = nil }
        } message: {
            Text(photoVM.error ?? "")
        }
        .toolbar {
            ToolbarItem(placement: .navigationBarLeading) {
                if isEditing {
                    Button("Cancel") {
                        resetEditFields()
                        isEditing = false
                    }
                }
            }
            ToolbarItem(placement: .topBarTrailing) {
                if isOwner && !isEditing {
                    Button {
                        isEditing = true
                    } label: {
                        Image(systemName: "pencil")
                    }
                } else if isEditing {
                    if isSaving {
                        ProgressView()
                    } else if hasChanges {
                        Button("Save") {
                            Task { await saveChanges() }
                        }
                        .fontWeight(.semibold)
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
        .alert("Error", isPresented: Binding(
            get: { saveError != nil },
            set: { if !$0 { saveError = nil } }
        )) {
            Button("OK") { saveError = nil }
        } message: {
            Text(saveError ?? "")
        }
    }

    private func editableInfoRow(icon: String, title: String, text: Binding<String>, placeholder: String) -> some View {
        HStack(spacing: 16) {
            Image(systemName: icon)
                .font(.title3)
                .foregroundStyle(Color.claudeSubtle)
                .frame(width: 28)
            VStack(alignment: .leading, spacing: 4) {
                Text(title)
                    .font(.caption)
                    .foregroundStyle(.secondary)
                TextField(placeholder, text: text)
                    .font(.body)
                    .foregroundStyle(.primary)
                    .autocorrectionDisabled()
                    .textInputAutocapitalization(.never)
            }
            Spacer()
        }
    }

    private func resetEditFields() {
        editAddress = cafe.address
        editEmail = cafe.email ?? ""
        editPhone = cafe.phoneNumber ?? ""
        editInstagram = cafe.instagramURL ?? ""
    }

    private func saveChanges() async {
        guard let url = URL(string: "\(Config.baseURL)/vendors/\(cafe.id)") else { return }
        struct Body: Encodable {
            let name: String
            let address: String
            let country: String
            let latitude: Double
            let longitude: Double
            let email: String?
            let phoneNumber: String?
            let instagramUrl: String?
        }
        let body = Body(
            name: cafe.name,
            address: editAddress,
            country: cafe.country,
            latitude: cafe.location.latitude,
            longitude: cafe.location.longitude,
            email: editEmail.isEmpty ? nil : editEmail,
            phoneNumber: editPhone.isEmpty ? nil : editPhone,
            instagramUrl: editInstagram.isEmpty ? nil : editInstagram
        )
        guard let json = try? JSONEncoder().encode(body) else { return }
        isSaving = true
        defer { isSaving = false }
        do {
            let data = try await apiClient.patch(url, json: json)
            let updatedCafe = try JSONDecoder().decode(Cafe.self, from: data)
            cafe = updatedCafe
            isEditing = false
            showToast = true
            Task {
                try? await Task.sleep(for: .seconds(2))
                showToast = false
            }
            onCafeSaved?(updatedCafe)
        } catch {
            saveError = error.localizedDescription
        }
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

/// Map section extracted into its own view with value-type inputs.
///
/// While the owner types in edit mode, every keystroke mutates `@State` on
/// `CafeDetailView`, re-evaluating its whole body. Keeping the MapKit view in
/// a child whose inputs (name + coordinates) don't change lets SwiftUI skip
/// re-rendering it, which keeps typing responsive.
private struct CafeMapSection: View {
    let name: String
    let latitude: Double
    let longitude: Double

    var body: some View {
        Map(initialPosition: .region(MKCoordinateRegion(
            center: CLLocationCoordinate2D(latitude: latitude, longitude: longitude),
            span: MKCoordinateSpan(latitudeDelta: 0.01, longitudeDelta: 0.01))),
            interactionModes: []
        ) {
            Marker(name, coordinate: CLLocationCoordinate2D(
                latitude: latitude, longitude: longitude))
        }
        .frame(height: 250)
        .cornerRadius(12)
        .padding(.horizontal)
    }
}

/// Review summary extracted into its own view so keystrokes in the parent's
/// edit fields don't rebuild it; it only re-renders when the observed
/// `ReviewViewModel.summary` actually changes.
private struct ReviewSummaryRow: View {
    let reviewVM: ReviewViewModel

    var body: some View {
        let count = reviewVM.summary?.totalCount ?? 0
        let avgText = count > 0
            ? String(format: "%.1f", reviewVM.summary!.averageRating)
            : "-"
        HStack(spacing: 0) {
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
    let mockAPI = MockAPIClient(getStub: { url in
        if url.absoluteString.contains("/loyalty/cards/mine") {
            return try JSONEncoder.api.encode(PreviewMocks.sampleCards)
        } else if url.absoluteString.contains("/reviews/summary") {
            return try JSONEncoder.api.encode(PreviewMocks.sampleReviewSummary)
        } else if url.absoluteString.contains("/photos") {
            return try JSONEncoder.api.encode(PreviewMocks.samplePhotos)
        }
        return Data()
    })
    let loyaltyVM = LoyaltyCardViewModel(apiClient: mockAPI)
    let reviewVM = ReviewViewModel(apiClient: mockAPI)
    NavigationStack {
        CafeDetailView(
            cafe: PreviewMocks.sampleCafe,
            loyaltyVM: loyaltyVM,
            reviewVM: reviewVM,
            apiClient: mockAPI
        )
    }
    .environment(AuthTokenStore.shared)
}

#Preview("Authenticated - Active Card") {
    let _ = AuthTokenStore.shared.token = "preview-token"
    let mockAPI = MockAPIClient(getStub: { url in
        if url.absoluteString.contains("/loyalty/cards/mine") {
            return try JSONEncoder.api.encode(PreviewMocks.sampleCards)
        } else if url.absoluteString.contains("/reviews/summary") {
            return try JSONEncoder.api.encode(PreviewMocks.sampleReviewSummary)
        } else if url.absoluteString.contains("/photos") {
            return try JSONEncoder.api.encode(PreviewMocks.samplePhotos)
        }
        return Data()
    })
    let loyaltyVM = LoyaltyCardViewModel(apiClient: mockAPI)
    let reviewVM = ReviewViewModel(apiClient: mockAPI)
    NavigationStack {
        CafeDetailView(
            cafe: PreviewMocks.sampleCafe,
            loyaltyVM: loyaltyVM,
            reviewVM: reviewVM,
            apiClient: mockAPI
        )
    }
    .environment(AuthTokenStore.shared)
}

#Preview("Owner - Edit Mode") {
    let mockAPI = MockAPIClient(
        getStub: { url in
            if url.absoluteString.contains("/photos") {
                return try JSONEncoder.api.encode(PreviewMocks.samplePhotos)
            }
            return Data()
        },
        patchStub: { url, _ in
            try JSONEncoder.api.encode(PreviewMocks.sampleCafe)
        }
    )
    NavigationStack {
        CafeDetailView(
            cafe: PreviewMocks.sampleCafe,
            loyaltyVM: LoyaltyCardViewModel(apiClient: mockAPI),
            reviewVM: ReviewViewModel(apiClient: mockAPI),
            isOwner: true,
            apiClient: mockAPI
        )
    }
    .environment(AuthTokenStore.shared)
}
