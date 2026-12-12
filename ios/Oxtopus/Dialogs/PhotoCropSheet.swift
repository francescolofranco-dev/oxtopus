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

    @State private var workingImage: UIImage
    @State private var zoom: CGFloat = 1.0
    @State private var lastZoom: CGFloat = 1.0
    @State private var offset: CGSize = .zero
    @State private var lastOffset: CGSize = .zero
    @State private var measuredViewport: CGSize = CGSize(width: 320, height: 320)
    @State private var saveError: String?

    init(
        sourceImage: UIImage,
        shape: PhotoCropShape,
        previewTitle: String,
        filePrefix: String,
        onDismiss: @escaping () -> Void,
        onPhotoSaved: @escaping (String) -> Void
    ) {
        self.sourceImage = sourceImage
        self.shape = shape
        self.previewTitle = previewTitle
        self.filePrefix = filePrefix
        self.onDismiss = onDismiss
        self.onPhotoSaved = onPhotoSaved
        _workingImage = State(initialValue: sourceImage.normalizedOrientation())
    }

    private func viewportSize(for containerSize: CGSize) -> CGSize {
        let viewportW = max(120, min(containerSize.width - 32, 320))
        let viewportH: CGFloat = switch shape {
        case .circle: viewportW
        case .coverBanner: viewportW / 1.6
        case .receipt: max(120, min(containerSize.height - 20, viewportW * 1.25))
        }
        return CGSize(width: viewportW, height: viewportH)
    }

    private var imagePixelWidth: Int {
        workingImage.cgImage?.width ?? max(1, Int(workingImage.size.width))
    }

    private var imagePixelHeight: Int {
        workingImage.cgImage?.height ?? max(1, Int(workingImage.size.height))
    }

    var body: some View {
        let bmpW = imagePixelWidth
        let bmpH = imagePixelHeight

        NavigationStack {
            VStack(spacing: 14) {
                Text(shapeTitle)
                    .font(.system(size: 13))
                    .foregroundStyle(c.muted)

                GeometryReader { geo in
                    let vp = viewportSize(for: geo.size)
                    let baseScale = CGFloat(
                        CropGeometry.baseAspectFitScale(
                            bitmapWidth: bmpW,
                            bitmapHeight: bmpH,
                            viewportWidthPx: Float(vp.width),
                            viewportHeightPx: Float(vp.height)
                        )
                    )
                    let totalScale = baseScale * zoom

                    ZStack {
                        Color.black.opacity(0.88)

                        Image(uiImage: workingImage)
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
                                            viewportWidthPx: Float(vp.width),
                                            viewportHeightPx: Float(vp.height),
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
                                            viewportWidthPx: Float(vp.width),
                                            viewportHeightPx: Float(vp.height),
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
                    .frame(width: vp.width, height: vp.height)
                    .clipShape(cropClipShape)
                    .overlay(cropBorder)
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
                    .onAppear {
                        measuredViewport = vp
                    }
                    .onChange(of: geo.size) { _, newSize in
                        measuredViewport = viewportSize(for: newSize)
                    }
                }

                HStack(spacing: 10) {
                    rotateButton(icon: "rotate.left", label: "Rotate left") {
                        workingImage = workingImage.rotated90(clockwise: false)
                        resetTransform()
                    }
                    rotateButton(icon: "rotate.right", label: "Rotate right") {
                        workingImage = workingImage.rotated90(clockwise: true)
                        resetTransform()
                    }
                    Spacer()
                    Button {
                        resetTransform()
                    } label: {
                        Text("Reset")
                            .font(.system(size: 13, weight: .semibold))
                            .foregroundStyle(c.primary)
                            .padding(.horizontal, 12)
                            .padding(.vertical, 7)
                            .background(c.mint)
                            .clipShape(Capsule())
                    }
                    .buttonStyle(.plain)
                }
                .padding(.horizontal, 24)

                HStack(spacing: 12) {
                    Text("Zoom")
                        .font(.system(size: 13, weight: .semibold))
                        .foregroundStyle(c.muted)
                    Slider(value: $zoom, in: 1.0...4.0)
                        .tint(c.primary)
                        .onChange(of: zoom) { _, newZoom in
                            lastZoom = newZoom
                            let clamped = CropGeometry.clampAspectPanOffset(
                                offsetX: Float(offset.width),
                                offsetY: Float(offset.height),
                                bitmapWidth: bmpW,
                                bitmapHeight: bmpH,
                                viewportWidthPx: Float(measuredViewport.width),
                                viewportHeightPx: Float(measuredViewport.height),
                                zoom: Float(newZoom)
                            )
                            let clampedSize = CGSize(width: CGFloat(clamped.x), height: CGFloat(clamped.y))
                            offset = clampedSize
                            lastOffset = clampedSize
                        }
                }
                .padding(.horizontal, 24)

                if let saveError {
                    Text(saveError)
                        .font(.system(size: 12, weight: .semibold))
                        .foregroundStyle(c.debt)
                        .padding(.horizontal, 24)
                }

                HStack(spacing: 12) {
                    OxtopusButton(title: "Cancel", isSecondary: true, action: onDismiss)
                    OxtopusButton(title: "Use photo", iconSystemName: "checkmark") {
                        saveError = nil
                        let rect = CropGeometry.computeAspectCropRect(
                            bitmapWidth: bmpW,
                            bitmapHeight: bmpH,
                            viewportWidthPx: Float(measuredViewport.width),
                            viewportHeightPx: Float(measuredViewport.height),
                            zoom: Float(zoom),
                            offsetX: Float(offset.width),
                            offsetY: Float(offset.height)
                        )
                        if let path = PhotoStorageService.saveCroppedImage(workingImage, cropRect: rect, filePrefix: filePrefix) {
                            onPhotoSaved(path)
                        } else {
                            saveError = "Failed to save photo. Please try again."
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

    private func resetTransform() {
        zoom = 1.0
        lastZoom = 1.0
        offset = .zero
        lastOffset = .zero
    }

    private func rotateButton(icon: String, label: String, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            HStack(spacing: 5) {
                Image(systemName: icon)
                    .font(.system(size: 13, weight: .semibold))
                Text(label)
                    .font(.system(size: 13, weight: .semibold))
            }
            .foregroundStyle(c.ink)
            .padding(.horizontal, 12)
            .padding(.vertical, 7)
            .background(c.card)
            .clipShape(Capsule())
            .overlay(Capsule().stroke(c.line, lineWidth: 1))
        }
        .buttonStyle(.plain)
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

struct ReceiptCropSheet: View {
    @Environment(\.oxtopusColors) private var c
    let sourceImage: UIImage
    let filePrefix: String
    let onDismiss: () -> Void
    let onPhotoSaved: (String) -> Void

    @State private var workingImage: UIImage
    @State private var leftNorm: Float = 0.04
    @State private var topNorm: Float = 0.04
    @State private var rightNorm: Float = 0.96
    @State private var bottomNorm: Float = 0.96
    @State private var dragStartRect: (l: Float, t: Float, r: Float, b: Float)?
    @State private var saveError: String?

    private let minSpan: Float = 0.14

    init(
        sourceImage: UIImage,
        filePrefix: String,
        onDismiss: @escaping () -> Void,
        onPhotoSaved: @escaping (String) -> Void
    ) {
        self.sourceImage = sourceImage
        self.filePrefix = filePrefix
        self.onDismiss = onDismiss
        self.onPhotoSaved = onPhotoSaved
        _workingImage = State(initialValue: sourceImage.normalizedOrientation())
    }

    private var imagePixelWidth: Int {
        workingImage.cgImage?.width ?? max(1, Int(workingImage.size.width))
    }

    private var imagePixelHeight: Int {
        workingImage.cgImage?.height ?? max(1, Int(workingImage.size.height))
    }

    var body: some View {
        let bmpW = imagePixelWidth
        let bmpH = imagePixelHeight

        NavigationStack {
            VStack(spacing: 14) {
                Text("Drag corners or box to crop your receipt")
                    .font(.system(size: 13))
                    .foregroundStyle(c.muted)

                GeometryReader { geo in
                    let stageW = max(120, geo.size.width - 24)
                    let stageH = max(160, geo.size.height - 16)
                    let fitScale = CGFloat(
                        CropGeometry.fitInsideStageScale(
                            bitmapWidth: bmpW,
                            bitmapHeight: bmpH,
                            stageWidthPx: Float(stageW),
                            stageHeightPx: Float(stageH)
                        )
                    )
                    let dispW = CGFloat(bmpW) * fitScale
                    let dispH = CGFloat(bmpH) * fitScale

                    let boxLeft = CGFloat(leftNorm) * dispW
                    let boxTop = CGFloat(topNorm) * dispH
                    let boxRight = CGFloat(rightNorm) * dispW
                    let boxBottom = CGFloat(bottomNorm) * dispH
                    let boxW = max(1, boxRight - boxLeft)
                    let boxH = max(1, boxBottom - boxTop)

                    ZStack(alignment: .topLeading) {
                        Image(uiImage: workingImage)
                            .resizable()
                            .frame(width: dispW, height: dispH)

                        // Dimmed surround using even-odd fill
                        Path { path in
                            path.addRect(CGRect(x: 0, y: 0, width: dispW, height: dispH))
                            path.addRect(CGRect(x: boxLeft, y: boxTop, width: boxW, height: boxH))
                        }
                        .fill(Color.black.opacity(0.55), style: FillStyle(eoFill: true))
                        .allowsHitTesting(false)

                        // Crop box interior drag + border + 3x3 rule-of-thirds grid
                        Rectangle()
                            .fill(Color.white.opacity(0.001))
                            .frame(width: boxW, height: boxH)
                            .overlay(
                                ZStack {
                                    Rectangle().stroke(Color.white, lineWidth: 2)
                                    Path { p in
                                        p.move(to: CGPoint(x: boxW / 3, y: 0))
                                        p.addLine(to: CGPoint(x: boxW / 3, y: boxH))
                                        p.move(to: CGPoint(x: 2 * boxW / 3, y: 0))
                                        p.addLine(to: CGPoint(x: 2 * boxW / 3, y: boxH))
                                        p.move(to: CGPoint(x: 0, y: boxH / 3))
                                        p.addLine(to: CGPoint(x: boxW, y: boxH / 3))
                                        p.move(to: CGPoint(x: 0, y: 2 * boxH / 3))
                                        p.addLine(to: CGPoint(x: boxW, y: 2 * boxH / 3))
                                    }
                                    .stroke(Color.white.opacity(0.45), lineWidth: 1)
                                }
                            )
                            .offset(x: boxLeft, y: boxTop)
                            .gesture(
                                DragGesture()
                                    .onChanged { value in
                                        if dragStartRect == nil {
                                            dragStartRect = (leftNorm, topNorm, rightNorm, bottomNorm)
                                        }
                                        guard let start = dragStartRect else { return }
                                        let dx = Float(value.translation.width / dispW)
                                        let dy = Float(value.translation.height / dispH)
                                        let w = start.r - start.l
                                        let h = start.b - start.t
                                        let newL = min(max(start.l + dx, 0), 1 - w)
                                        let newT = min(max(start.t + dy, 0), 1 - h)
                                        leftNorm = newL
                                        rightNorm = newL + w
                                        topNorm = newT
                                        bottomNorm = newT + h
                                    }
                                    .onEnded { _ in dragStartRect = nil }
                            )

                        cornerHandle(x: boxLeft, y: boxTop, dispW: dispW, dispH: dispH, corner: .topLeft)
                        cornerHandle(x: boxRight, y: boxTop, dispW: dispW, dispH: dispH, corner: .topRight)
                        cornerHandle(x: boxLeft, y: boxBottom, dispW: dispW, dispH: dispH, corner: .bottomLeft)
                        cornerHandle(x: boxRight, y: boxBottom, dispW: dispW, dispH: dispH, corner: .bottomRight)
                    }
                    .frame(width: dispW, height: dispH)
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
                }

                HStack(spacing: 10) {
                    receiptActionButton(icon: "rotate.left", label: "Rotate left") {
                        workingImage = workingImage.rotated90(clockwise: false)
                        resetCropBox()
                    }
                    receiptActionButton(icon: "rotate.right", label: "Rotate right") {
                        workingImage = workingImage.rotated90(clockwise: true)
                        resetCropBox()
                    }
                    Spacer()
                    Button {
                        resetCropBox()
                    } label: {
                        Text("Reset")
                            .font(.system(size: 13, weight: .semibold))
                            .foregroundStyle(c.primary)
                            .padding(.horizontal, 12)
                            .padding(.vertical, 7)
                            .background(c.mint)
                            .clipShape(Capsule())
                    }
                    .buttonStyle(.plain)
                }
                .padding(.horizontal, 24)

                if let saveError {
                    Text(saveError)
                        .font(.system(size: 12, weight: .semibold))
                        .foregroundStyle(c.debt)
                        .padding(.horizontal, 24)
                }

                HStack(spacing: 12) {
                    OxtopusButton(title: "Cancel", isSecondary: true, action: onDismiss)
                    OxtopusButton(title: "Use photo", iconSystemName: "checkmark") {
                        saveError = nil
                        let rect = CropGeometry.computeNormalizedCropRect(
                            bitmapWidth: bmpW,
                            bitmapHeight: bmpH,
                            leftNorm: leftNorm,
                            topNorm: topNorm,
                            rightNorm: rightNorm,
                            bottomNorm: bottomNorm
                        )
                        if let path = PhotoStorageService.saveCroppedImage(
                            workingImage,
                            cropRect: rect,
                            filePrefix: filePrefix,
                            maxDimension: 1800
                        ) {
                            onPhotoSaved(path)
                        } else {
                            saveError = "Failed to save receipt. Please try again."
                        }
                    }
                }
                .padding(.horizontal, 20)
                .padding(.bottom, 16)
            }
            .background(c.bg.ignoresSafeArea())
            .navigationTitle("Crop receipt")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel", action: onDismiss)
                }
            }
        }
    }

    private enum Corner { case topLeft, topRight, bottomLeft, bottomRight }

    private func cornerHandle(x: CGFloat, y: CGFloat, dispW: CGFloat, dispH: CGFloat, corner: Corner) -> some View {
        Circle()
            .fill(c.primary)
            .frame(width: 22, height: 22)
            .overlay(Circle().stroke(Color.white, lineWidth: 2))
            .contentShape(Rectangle().size(width: 44, height: 44))
            .offset(x: x - 11, y: y - 11)
            .gesture(
                DragGesture()
                    .onChanged { value in
                        if dragStartRect == nil {
                            dragStartRect = (leftNorm, topNorm, rightNorm, bottomNorm)
                        }
                        guard let start = dragStartRect else { return }
                        let dx = Float(value.translation.width / dispW)
                        let dy = Float(value.translation.height / dispH)
                        switch corner {
                        case .topLeft:
                            leftNorm = min(max(start.l + dx, 0), start.r - minSpan)
                            topNorm = min(max(start.t + dy, 0), start.b - minSpan)
                        case .topRight:
                            rightNorm = max(min(start.r + dx, 1), start.l + minSpan)
                            topNorm = min(max(start.t + dy, 0), start.b - minSpan)
                        case .bottomLeft:
                            leftNorm = min(max(start.l + dx, 0), start.r - minSpan)
                            bottomNorm = max(min(start.b + dy, 1), start.t + minSpan)
                        case .bottomRight:
                            rightNorm = max(min(start.r + dx, 1), start.l + minSpan)
                            bottomNorm = max(min(start.b + dy, 1), start.t + minSpan)
                        }
                    }
                    .onEnded { _ in dragStartRect = nil }
            )
    }

    private func resetCropBox() {
        leftNorm = 0.04
        topNorm = 0.04
        rightNorm = 0.96
        bottomNorm = 0.96
    }

    private func receiptActionButton(icon: String, label: String, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            HStack(spacing: 5) {
                Image(systemName: icon)
                    .font(.system(size: 13, weight: .semibold))
                Text(label)
                    .font(.system(size: 13, weight: .semibold))
            }
            .foregroundStyle(c.ink)
            .padding(.horizontal, 12)
            .padding(.vertical, 7)
            .background(c.card)
            .clipShape(Capsule())
            .overlay(Capsule().stroke(c.line, lineWidth: 1))
        }
        .buttonStyle(.plain)
    }
}

struct ReceiptLightboxView: View {
    let imagePath: String
    let title: String
    let onDismiss: () -> Void

    @State private var scale: CGFloat = 1.0
    @State private var lastScale: CGFloat = 1.0
    @State private var offset: CGSize = .zero
    @State private var lastOffset: CGSize = .zero

    var body: some View {
        GeometryReader { geo in
            ZStack(alignment: .top) {
                Color.black.ignoresSafeArea()

                if let uiImage = UIImage(contentsOfFile: imagePath) {
                    Image(uiImage: uiImage)
                        .resizable()
                        .scaledToFit()
                        .scaleEffect(scale)
                        .offset(offset)
                        .gesture(
                            DragGesture()
                                .onChanged { value in
                                    guard scale > 1.01 else { return }
                                    let maxX = geo.size.width * (scale - 1.0) / 2.0
                                    let maxY = geo.size.height * (scale - 1.0) / 2.0
                                    let rawX = lastOffset.width + value.translation.width
                                    let rawY = lastOffset.height + value.translation.height
                                    offset = CGSize(
                                        width: min(max(rawX, -maxX), maxX),
                                        height: min(max(rawY, -maxY), maxY)
                                    )
                                }
                                .onEnded { _ in
                                    lastOffset = offset
                                }
                        )
                        .simultaneousGesture(
                            MagnificationGesture()
                                .onChanged { value in
                                    scale = min(max(lastScale * value, 1.0), 4.0)
                                }
                                .onEnded { _ in
                                    if scale < 1.05 {
                                        withAnimation {
                                            scale = 1.0
                                            lastScale = 1.0
                                            offset = .zero
                                            lastOffset = .zero
                                        }
                                    } else {
                                        lastScale = scale
                                    }
                                }
                        )
                        .frame(maxWidth: .infinity, maxHeight: .infinity)
                } else {
                    VStack(spacing: 12) {
                        Image(systemName: "photo")
                            .font(.system(size: 38))
                            .foregroundStyle(.white.opacity(0.6))
                        Text("Receipt image unavailable")
                            .font(.system(size: 15, weight: .semibold))
                            .foregroundStyle(.white.opacity(0.8))
                    }
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
                }

                HStack(alignment: .center, spacing: 12) {
                    VStack(alignment: .leading, spacing: 2) {
                        Text(title)
                            .font(.system(size: 16, weight: .bold))
                            .foregroundStyle(.white)
                            .lineLimit(1)
                        Text("Pinch to zoom receipt")
                            .font(.system(size: 12))
                            .foregroundStyle(.white.opacity(0.72))
                    }
                    Spacer()
                    if scale > 1.02 {
                        Button {
                            withAnimation {
                                scale = 1.0
                                lastScale = 1.0
                                offset = .zero
                                lastOffset = .zero
                            }
                        } label: {
                            Text("Reset zoom")
                                .font(.system(size: 12, weight: .bold))
                                .foregroundStyle(.white)
                                .padding(.horizontal, 12)
                                .padding(.vertical, 7)
                                .background(Color.white.opacity(0.2))
                                .clipShape(Capsule())
                        }
                        .buttonStyle(.plain)
                    }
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
