import SwiftUI

struct PhotoCarouselView: View {
    let photos: [VendorPhoto]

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
                        .clipped()
                }
            }
            .tabViewStyle(.page(indexDisplayMode: .automatic))
            .frame(height: 240)
        }
    }
}
