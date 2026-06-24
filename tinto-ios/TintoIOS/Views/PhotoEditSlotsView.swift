import SwiftUI
import PhotosUI
import UIKit

struct PhotoEditSlotsView: View {
    var vm: CafePhotoViewModel

    @State private var pendingReplaceId: UUID? = nil
    @State private var showSourceDialog = false
    @State private var showCamera = false
    @State private var showLibraryPicker = false
    @State private var pickerItem: PhotosPickerItem? = nil

    var body: some View {
        HStack(spacing: 8) {
            ForEach(0..<3, id: \.self) { index in
                slotView(at: index)
                    .frame(maxWidth: .infinity)
                    .frame(height: 110)
            }
        }
        .padding(.horizontal)
        .confirmationDialog("Add Photo", isPresented: $showSourceDialog) {
            if UIImagePickerController.isSourceTypeAvailable(.camera) {
                Button("Camera") { showCamera = true }
            }
            Button("Photo Library") { showLibraryPicker = true }
            Button("Cancel", role: .cancel) { pendingReplaceId = nil }
        }
        .photosPicker(isPresented: $showLibraryPicker, selection: $pickerItem, matching: .images)
        .sheet(isPresented: $showCamera) {
            CameraPickerView { image in
                handleImage(image)
            }
        }
        .onChange(of: pickerItem) { _, item in
            guard let item else { return }
            Task {
                defer { pickerItem = nil }
                do {
                    guard let data = try await item.loadTransferable(type: Data.self),
                          let image = UIImage(data: data) else {
                        vm.error = "That photo couldn't be opened. Try a different photo."
                        return
                    }
                    handleImage(image)
                } catch {
                    // Common on the Simulator: its stock photos are iCloud stubs that
                    // can't be exported (CloudPhotoLibraryErrorDomain 1006). On device
                    // this means the photo isn't fully downloaded from iCloud.
                    vm.error = "Couldn't load that photo. If it's stored in iCloud, open it in Photos to download it first, then try again."
                }
            }
        }
    }

    @ViewBuilder
    private func slotView(at index: Int) -> some View {
        if index < vm.photos.count {
            filledSlot(photo: vm.photos[index])
        } else {
            emptySlot
        }
    }

    @ViewBuilder
    private func filledSlot(photo: CafePhoto) -> some View {
        ZStack(alignment: .topTrailing) {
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
                .cornerRadius(8)
                .contentShape(Rectangle())
                .onTapGesture {
                    pendingReplaceId = photo.id
                    showSourceDialog = true
                }

            Button {
                Task { await vm.delete(photoId: photo.id) }
            } label: {
                Image(systemName: "trash.fill")
                    .font(.caption2)
                    .foregroundStyle(.white)
                    .padding(5)
                    .background(Color.black.opacity(0.55))
                    .clipShape(Circle())
            }
            .padding(4)
        }
    }

    private var emptySlot: some View {
        RoundedRectangle(cornerRadius: 8)
            .stroke(style: StrokeStyle(lineWidth: 1.5, dash: [6, 4]))
            .foregroundStyle(Color.claudeSubtle.opacity(0.5))
            .overlay {
                Image(systemName: "plus")
                    .font(.title3)
                    .foregroundStyle(Color.claudeSubtle)
            }
            .contentShape(Rectangle())
            .onTapGesture {
                pendingReplaceId = nil
                showSourceDialog = true
            }
    }

    private func handleImage(_ image: UIImage) {
        let resizedImage = image.resized(toMaxDimension: 1200)
        guard let data = resizedImage.jpegData(compressionQuality: 0.75) else { return }
        let replaceId = pendingReplaceId
        pendingReplaceId = nil
        Task {
            if let id = replaceId {
                await vm.replace(photoId: id, imageData: data, mimeType: "image/jpeg")
            } else {
                await vm.upload(imageData: data, mimeType: "image/jpeg")
            }
        }
    }
}

private struct CameraPickerView: UIViewControllerRepresentable {
    let onImage: (UIImage) -> Void
    @Environment(\.dismiss) private var dismiss

    func makeCoordinator() -> Coordinator { Coordinator(self) }

    func makeUIViewController(context: Context) -> UIImagePickerController {
        let picker = UIImagePickerController()
        picker.sourceType = .camera
        picker.delegate = context.coordinator
        return picker
    }

    func updateUIViewController(_ uiViewController: UIImagePickerController, context: Context) {}

    class Coordinator: NSObject, UIImagePickerControllerDelegate, UINavigationControllerDelegate {
        let parent: CameraPickerView
        init(_ parent: CameraPickerView) { self.parent = parent }

        func imagePickerController(_ picker: UIImagePickerController, didFinishPickingMediaWithInfo info: [UIImagePickerController.InfoKey: Any]) {
            if let image = info[.originalImage] as? UIImage {
                parent.onImage(image)
            }
            parent.dismiss()
        }

        func imagePickerControllerDidCancel(_ picker: UIImagePickerController) {
            parent.dismiss()
        }
    }
}

private extension UIImage {
    func resized(toMaxDimension maxDimension: CGFloat) -> UIImage {
        let aspectRatio = size.width / size.height
        var newSize: CGSize
        
        if aspectRatio > 1 {
            // Landscape
            let newWidth = min(size.width, maxDimension)
            newSize = CGSize(width: newWidth, height: newWidth / aspectRatio)
        } else {
            // Portrait or Square
            let newHeight = min(size.height, maxDimension)
            newSize = CGSize(width: newHeight * aspectRatio, height: newHeight)
        }
        
        // Return self if already smaller than the max dimension
        if size.width <= newSize.width && size.height <= newSize.height {
            return self
        }
        
        let format = UIGraphicsImageRendererFormat.default()
        format.scale = 1.0 // Render with 1.0 scale to keep exact pixel dimensions
        let renderer = UIGraphicsImageRenderer(size: newSize, format: format)
        return renderer.image { _ in
            draw(in: CGRect(origin: .zero, size: newSize))
        }
    }
}
