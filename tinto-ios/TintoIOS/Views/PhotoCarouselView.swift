import SwiftUI

struct PhotoCarouselView: View {
    let photos: [CafePhoto]
    /// Called after a photo is reported (reported photos are hidden immediately).
    var onReported: () -> Void = {}

    @Environment(AuthTokenStore.self) private var authTokenStore
    @State private var reportingPhoto: CafePhoto?

    var body: some View {
        if !photos.isEmpty {
            TabView {
                ForEach(photos) { photo in
                    Color.claudeSand
                        .overlay {
                            AsyncImage(url: URL(string: photo.url)) { phase in
                                switch phase {
                                case .success(let image):
                                    image.resizable().scaledToFill()
                                case .empty:
                                    ProgressView()
                                default:
                                    Color.clear
                                }
                            }
                        }
                        .overlay(alignment: .topTrailing) {
                            if authTokenStore.token != nil {
                                Button {
                                    reportingPhoto = photo
                                } label: {
                                    Image(systemName: "flag")
                                        .font(.subheadline)
                                        .foregroundStyle(Color.claudeBackground)
                                        .padding(8)
                                        .background(Color.claudeInk.opacity(0.55), in: Circle())
                                        .padding(10)
                                }
                            }
                        }
                        .clipped()
                }
            }
            .tabViewStyle(.page(indexDisplayMode: .automatic))
            .frame(height: 240)
            .sheet(item: $reportingPhoto) { photo in
                ReportContentView(contentType: .photo, contentId: photo.id, onReported: onReported)
            }
        }
    }
}
