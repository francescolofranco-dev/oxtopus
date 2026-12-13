import CryptoKit
import Foundation
import OxtopusCore
import UIKit

enum PhotoStorageService {

    private static var photosDirectory: URL {
        let base = FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask).first
            ?? FileManager.default.temporaryDirectory
        let dir = base.appendingPathComponent("oxtopus_photos", isDirectory: true)
        try? FileManager.default.createDirectory(at: dir, withIntermediateDirectories: true)
        return dir
    }

    private static var cloudCacheDirectory: URL {
        let base = FileManager.default.urls(for: .cachesDirectory, in: .userDomainMask).first
            ?? FileManager.default.temporaryDirectory
        let dir = base.appendingPathComponent("oxtopus_cloud_photos", isDirectory: true)
        try? FileManager.default.createDirectory(at: dir, withIntermediateDirectories: true)
        return dir
    }

    static func cachedCloudPhotoURL(storagePath: String) -> URL {
        let digest = SHA256.hash(data: Data(storagePath.utf8))
        let hex = digest.map { String(format: "%02x", $0) }.joined()
        return cloudCacheDirectory.appendingPathComponent("\(hex).jpg")
    }

    static func existingCachedCloudPhotoPath(storagePath: String) -> String? {
        let url = cachedCloudPhotoURL(storagePath: storagePath)
        guard FileManager.default.fileExists(atPath: url.path),
              let attrs = try? FileManager.default.attributesOfItem(atPath: url.path),
              let size = attrs[.size] as? NSNumber,
              size.intValue > 0 else {
            return nil
        }
        return url.path
    }

    static func saveCroppedImage(
        _ image: UIImage,
        cropRect: CropRectPx?,
        filePrefix: String,
        maxDimension: CGFloat = 1440
    ) -> String? {
        let normalized = image.normalizedOrientation()
        let cropped: UIImage
        if let cropRect, let cg = normalized.cgImage {
            let clampedLeft = max(0, min(cropRect.left, cg.width - 1))
            let clampedTop = max(0, min(cropRect.top, cg.height - 1))
            let clampedW = max(1, min(cropRect.width, cg.width - clampedLeft))
            let clampedH = max(1, min(cropRect.height, cg.height - clampedTop))
            let rect = CGRect(x: clampedLeft, y: clampedTop, width: clampedW, height: clampedH)
            if let cut = cg.cropping(to: rect) {
                cropped = UIImage(cgImage: cut, scale: 1.0, orientation: .up)
            } else {
                cropped = normalized
            }
        } else {
            cropped = normalized
        }

        let resized = cropped.scaledDown(maxDimension: maxDimension)
        guard let data = resized.jpegData(compressionQuality: 0.88) else { return nil }

        let filename = "\(filePrefix)_\(UUID().uuidString.lowercased()).jpg"
        let dest = photosDirectory.appendingPathComponent(filename)
        do {
            try data.write(to: dest, options: .atomic)
            return dest.path
        } catch {
            return nil
        }
    }

    static func deletePhotoIfInternal(_ path: String?) {
        guard let path, !path.isEmpty else { return }
        let internalPrefix = photosDirectory.path
        guard path.hasPrefix(internalPrefix) else { return }
        try? FileManager.default.removeItem(atPath: path)
    }

    static func compressFileToMaxBytes(sourcePath: String, maxBytes: Int) -> Data? {
        guard let image = UIImage(contentsOfFile: sourcePath)?.normalizedOrientation() else { return nil }
        var working = image.scaledDown(maxDimension: 1600)
        var quality: CGFloat = 0.86

        while quality >= 0.35 {
            if let data = working.jpegData(compressionQuality: quality), data.count <= maxBytes {
                return data
            }
            quality -= 0.12
        }

        working = working.scaledDown(maxDimension: 960)
        quality = 0.72
        while quality >= 0.30 {
            if let data = working.jpegData(compressionQuality: quality), data.count <= maxBytes {
                return data
            }
            quality -= 0.12
        }

        guard let finalData = working.jpegData(compressionQuality: 0.30),
              finalData.count <= maxBytes else {
            return nil
        }
        return finalData
    }
}

extension UIImage {
    func normalizedOrientation() -> UIImage {
        if imageOrientation == .up { return self }
        let renderer = UIGraphicsImageRenderer(size: size)
        return renderer.image { _ in
            draw(in: CGRect(origin: .zero, size: size))
        }
    }

    func scaledDown(maxDimension: CGFloat) -> UIImage {
        let maxSide = max(size.width, size.height)
        guard maxSide > maxDimension, maxSide > 0 else { return self }
        let ratio = maxDimension / maxSide
        let targetSize = CGSize(width: floor(size.width * ratio), height: floor(size.height * ratio))
        let format = UIGraphicsImageRendererFormat.default()
        format.scale = 1.0
        let renderer = UIGraphicsImageRenderer(size: targetSize, format: format)
        return renderer.image { _ in
            draw(in: CGRect(origin: .zero, size: targetSize))
        }
    }

    func rotated90(clockwise: Bool) -> UIImage {
        let base = normalizedOrientation()
        let targetSize = CGSize(width: base.size.height, height: base.size.width)
        let format = UIGraphicsImageRendererFormat.default()
        format.scale = base.scale
        let renderer = UIGraphicsImageRenderer(size: targetSize, format: format)
        return renderer.image { ctx in
            ctx.cgContext.translateBy(x: targetSize.width / 2, y: targetSize.height / 2)
            ctx.cgContext.rotate(by: clockwise ? .pi / 2 : -.pi / 2)
            base.draw(in: CGRect(
                x: -base.size.width / 2,
                y: -base.size.height / 2,
                width: base.size.width,
                height: base.size.height
            ))
        }
    }
}
