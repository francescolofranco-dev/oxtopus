import OxtopusCore
import PhotosUI
import SwiftUI
import UIKit

enum PhotoCropShape {
    case circle
    case coverBanner
    case receipt
}

struct PhotoCropSheet: View {
    @Environment(\.oxtopusColors) private var c
    let sourceImage: UIImage
    let shape: PhotoCropShape
    let previewTitle: String
    let filePrefix: String
    let onDismiss: () -> Void
    let onPhotoSaved: (String) -> Void

    @State private var zoom: CGFloat = 1.0
    @State private var lastZoom: CGFloat = 1.0
    @State private var offset: CGSize = .zero
    @State private var lastOffset: CGSize = .zero

    private var normalizedImage: UIImage {
        sourceImage.normalizedOrientation()
    }

    var body: some View {
        let img = normalizedImage
        let bmpW = Int(img.size.width)
        let bmpH = Int(img.size.height)

        NavigationStack {
            VStack(spacing: 18) {
                Text(shapeTitle)
                    .font(.system(size: 13))
                    .foregroundStyle(c.muted)

                GeometryReader { geo in
                    let viewportW = min(geo.size.width - 32, 320)
                    let viewportH: CGFloat = switch shape {
                    case .circle: viewportW
                    case .coverBanner: viewportW * 9.0 / 16.0
                    case .receipt: min(geo.size.height - 20, viewportW * 1.25)
                    }

                    let baseScale = CGFloat(
                        CropGeometry.baseAspectFitScale(
                            bitmapWidth: bmpW,
                            bitmapHeight: bmpH,
                            viewportWidthPx: Float(viewportW),
                            viewportHeightPx: Float(viewportH)
                        )
                    )
                    let totalScale = baseScale * zoom

                    ZStack {
                        Color.black.opacity(0.88)

                        Image(uiImage: img)
                            .resizable()
                            .frame(width: CGFloat(bmpW) * totalScale, height: CGFloat(bmpH) * totalScale)
                            .offset(offset)
                            .gesture(
                                DragGesture()
                                    .onChanged { value in
                                        let rawX = lastOffset.width + value.translation.width
                                        let rawY = lastOffset.height + value.translation.height
                                        let clamped = CropGeometry.clampAspectPanOffset(
                                            offsetX: Float(rawX),
                                            offsetY: Float(rawY),
                                            bitmapWidth: bmpW,
                                            bitmapHeight: bmpH,
                                            viewportWidthPx: Float(viewportW),
                                            viewportHeightPx: Float(viewportH),
                                            zoom: Float(zoom)
                                        )
                                        offset = CGSize(width: CGFloat(clamped.x), height: CGFloat(clamped.y))
                                    }
                                    .onEnded { _ in
                                        lastOffset = offset
                                    }
                            )
                            .simultaneousGesture(
                                MagnificationGesture()
                                    .onChanged { value in
                                        let nextZoom = min(max(lastZoom * value, 1.0), 4.0)
                                        zoom = nextZoom
                                        let clamped = CropGeometry.clampAspectPanOffset(
                                            offsetX: Float(offset.width),
                                            offsetY: Float(offset.height),
                                            bitmapWidth: bmpW,
                                            bitmapHeight: bmpH,
                                            viewportWidthPx: Float(viewportW),
                                            viewportHeightPx: Float(viewportH),
                                            zoom: Float(nextZoom)
                                        )
                                        offset = CGSize(width: CGFloat(clamped.x), height: CGFloat(clamped.y))
                                    }
                                    .onEnded { _ in
                                        lastZoom = zoom
                                        lastOffset = offset
                                    }
                            )
                    }
                    .frame(width: viewportW, height: viewportH)
                    .clipShape(cropClipShape)
                    .overlay(cropBorder)
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
                }

                HStack(spacing: 12) {
                    Text("Zoom")
                        .font(.system(size: 13, weight: .semibold))
                        .foregroundStyle(c.muted)
                    Slider(value: $zoom, in: 1.0...4.0)
                        .tint(c.primary)
                        .onChange(of: zoom) { _, newZoom in
                            lastZoom = newZoom
                        }
                }
                .padding(.horizontal, 24)

                HStack(spacing: 12) {
                    OxtopusButton(title: "Cancel", isSecondary: true, action: onDismiss)
                    OxtopusButton(title: "Use photo", iconSystemName: "checkmark") {
                        let viewportW: Float = 320
                        let viewportH: Float = switch shape {
                        case .circle: 320
                        case .coverBanner: 320 * 9.0 / 16.0
                        case .receipt: 400
                        }
                        let rect = CropGeometry.computeAspectCropRect(
                            bitmapWidth: bmpW,
                            bitmapHeight: bmpH,
                            viewportWidthPx: viewportW,
                            viewportHeightPx: viewportH,
                            zoom: Float(zoom),
                            offsetX: Float(offset.width),
                            offsetY: Float(offset.height)
                        )
                        if let path = PhotoStorageService.saveCroppedImage(img, cropRect: rect, filePrefix: filePrefix) {
                            onPhotoSaved(path)
                        } else {
                            onDismiss()
                        }
                    }
                }
                .padding(.horizontal, 20)
                .padding(.bottom, 16)
            }
            .background(c.bg.ignoresSafeArea())
            .navigationTitle(previewTitle.isEmpty ? "Adjust photo" : previewTitle)
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel", action: onDismiss)
                }
            }
        }
    }

    private var shapeTitle: String {
        switch shape {
        case .circle: return "Pinch and drag to frame your profile photo"
        case .coverBanner: return "Pinch and drag to frame your trip cover"
        case .receipt: return "Pinch and drag to crop your receipt"
        }
    }

    private var cropClipShape: AnyShape {
        switch shape {
        case .circle: return AnyShape(Circle())
        case .coverBanner, .receipt: return AnyShape(RoundedRectangle(cornerRadius: 18, style: .continuous))
        }
    }

    @ViewBuilder
    private var cropBorder: some View {
        switch shape {
        case .circle:
            Circle().stroke(Color.white.opacity(0.85), lineWidth: 2)
        case .coverBanner, .receipt:
            RoundedRectangle(cornerRadius: 18, style: .continuous)
                .stroke(Color.white.opacity(0.85), lineWidth: 2)
        }
    }
}

struct ReceiptLightboxView: View {
    let imagePath: String
    let title: String
    let onDismiss: () -> Void

    @State private var scale: CGFloat = 1.0

    var body: some View {
        ZStack(alignment: .topTrailing) {
            Color.black.ignoresSafeArea()

            if let uiImage = UIImage(contentsOfFile: imagePath) {
                Image(uiImage: uiImage)
                    .resizable()
                    .scaledToFit()
                    .scaleEffect(scale)
                    .gesture(
                        MagnificationGesture()
                            .onChanged { value in
                                scale = min(max(value, 1.0), 4.0)
                            }
                            .onEnded { _ in
                                if scale < 1.05 {
                                    withAnimation { scale = 1.0 }
                                }
                            }
                    )
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
            }

            HStack {
                Text(title)
                    .font(.system(size: 16, weight: .bold))
                    .foregroundStyle(.white)
                    .lineLimit(1)
                Spacer()
                Button(action: onDismiss) {
                    Image(systemName: "xmark")
                        .font(.system(size: 15, weight: .bold))
                        .foregroundStyle(.white)
                        .frame(width: 36, height: 36)
                        .background(Color.white.opacity(0.18))
                        .clipShape(Circle())
                }
            }
            .padding(.horizontal, 20)
            .padding(.top, 16)
        }
    }
}

struct CameraPickerView: UIViewControllerRepresentable {
    let onImagePicked: (UIImage?) -> Void

    func makeUIViewController(context: Context) -> UIImagePickerController {
        let picker = UIImagePickerController()
        picker.sourceType = UIImagePickerController.isSourceTypeAvailable(.camera) ? .camera : .photoLibrary
        picker.delegate = context.coordinator
        return picker
    }

    func updateUIViewController(_ uiViewController: UIImagePickerController, context: Context) {}

    func makeCoordinator() -> Coordinator {
        Coordinator(onImagePicked: onImagePicked)
    }

    final class Coordinator: NSObject, UIImagePickerControllerDelegate, UINavigationControllerDelegate {
        let onImagePicked: (UIImage?) -> Void

        init(onImagePicked: @escaping (UIImage?) -> Void) {
            self.onImagePicked = onImagePicked
        }

        func imagePickerController(
            _ picker: UIImagePickerController,
            didFinishPickingMediaWithInfo info: [UIImagePickerController.InfoKey: Any]
        ) {
            let image = info[.originalImage] as? UIImage
            picker.dismiss(animated: true) {
                self.onImagePicked(image)
            }
        }

        func imagePickerControllerDidCancel(_ picker: UIImagePickerController) {
            picker.dismiss(animated: true) {
                self.onImagePicked(nil)
            }
        }
    }
}
