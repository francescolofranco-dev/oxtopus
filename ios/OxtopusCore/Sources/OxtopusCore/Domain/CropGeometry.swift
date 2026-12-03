import Foundation

public struct CropRectPx: Equatable, Sendable {
    public let left: Int
    public let top: Int
    public let width: Int
    public let height: Int

    public init(left: Int, top: Int, width: Int, height: Int) {
        self.left = left
        self.top = top
        self.width = width
        self.height = height
    }
}

public enum CropGeometry {

    public static func baseFitScale(bitmapWidth: Int, bitmapHeight: Int, viewportPx: Float) -> Float {
        if bitmapWidth <= 0 || bitmapHeight <= 0 || viewportPx <= 0 { return 1 }
        return max(viewportPx / Float(bitmapWidth), viewportPx / Float(bitmapHeight))
    }

    public static func clampPanOffset(
        offsetX: Float,
        offsetY: Float,
        bitmapWidth: Int,
        bitmapHeight: Int,
        viewportPx: Float,
        zoom: Float
    ) -> (x: Float, y: Float) {
        if bitmapWidth <= 0 || bitmapHeight <= 0 || viewportPx <= 0 { return (0, 0) }
        let scale = baseFitScale(bitmapWidth: bitmapWidth, bitmapHeight: bitmapHeight, viewportPx: viewportPx) * max(zoom, 1)
        let maxDx = max(0, (Float(bitmapWidth) * scale - viewportPx) / 2)
        let maxDy = max(0, (Float(bitmapHeight) * scale - viewportPx) / 2)
        return (min(max(offsetX, -maxDx), maxDx), min(max(offsetY, -maxDy), maxDy))
    }

    public static func computeSourceCropRect(
        bitmapWidth: Int,
        bitmapHeight: Int,
        viewportPx: Float,
        zoom: Float,
        offsetX: Float,
        offsetY: Float
    ) -> CropRectPx {
        if bitmapWidth <= 0 || bitmapHeight <= 0 {
            return CropRectPx(left: 0, top: 0, width: 1, height: 1)
        }
        if viewportPx <= 0 {
            let side = max(1, min(bitmapWidth, bitmapHeight))
            return CropRectPx(left: (bitmapWidth - side) / 2, top: (bitmapHeight - side) / 2, width: side, height: side)
        }

        let effectiveZoom = max(zoom, 1)
        let scale = baseFitScale(bitmapWidth: bitmapWidth, bitmapHeight: bitmapHeight, viewportPx: viewportPx) * effectiveZoom
        let clamped = clampPanOffset(
            offsetX: offsetX,
            offsetY: offsetY,
            bitmapWidth: bitmapWidth,
            bitmapHeight: bitmapHeight,
            viewportPx: viewportPx,
            zoom: effectiveZoom
        )

        let scaledW = Float(bitmapWidth) * scale
        let scaledH = Float(bitmapHeight) * scale
        let imgLeft = (viewportPx - scaledW) / 2 + clamped.x
        let imgTop = (viewportPx - scaledH) / 2 + clamped.y

        let rawLeft = min(max(Int((-imgLeft / scale).rounded()), 0), bitmapWidth - 1)
        let rawTop = min(max(Int((-imgTop / scale).rounded()), 0), bitmapHeight - 1)
        let maxSide = max(1, min(bitmapWidth - rawLeft, bitmapHeight - rawTop))
        let side = min(max(Int((viewportPx / scale).rounded()), 1), maxSide)

        return CropRectPx(left: rawLeft, top: rawTop, width: side, height: side)
    }

    public static func fitInsideStageScale(
        bitmapWidth: Int,
        bitmapHeight: Int,
        stageWidthPx: Float,
        stageHeightPx: Float
    ) -> Float {
        if bitmapWidth <= 0 || bitmapHeight <= 0 || stageWidthPx <= 0 || stageHeightPx <= 0 {
            return 1
        }
        return min(stageWidthPx / Float(bitmapWidth), stageHeightPx / Float(bitmapHeight))
    }

    public static func computeNormalizedCropRect(
        bitmapWidth: Int,
        bitmapHeight: Int,
        leftNorm: Float,
        topNorm: Float,
        rightNorm: Float,
        bottomNorm: Float
    ) -> CropRectPx {
        if bitmapWidth <= 0 || bitmapHeight <= 0 {
            return CropRectPx(left: 0, top: 0, width: 1, height: 1)
        }
        let l = min(max(min(leftNorm, rightNorm), 0), 1)
        let r = min(max(max(leftNorm, rightNorm), 0), 1)
        let t = min(max(min(topNorm, bottomNorm), 0), 1)
        let b = min(max(max(topNorm, bottomNorm), 0), 1)

        let leftPx = min(max(Int((l * Float(bitmapWidth)).rounded()), 0), bitmapWidth - 1)
        let topPx = min(max(Int((t * Float(bitmapHeight)).rounded()), 0), bitmapHeight - 1)
        let rightPx = min(max(Int((r * Float(bitmapWidth)).rounded()), leftPx + 1), bitmapWidth)
        let bottomPx = min(max(Int((b * Float(bitmapHeight)).rounded()), topPx + 1), bitmapHeight)

        return CropRectPx(
            left: leftPx,
            top: topPx,
            width: max(1, rightPx - leftPx),
            height: max(1, bottomPx - topPx)
        )
    }

    public static func baseAspectFitScale(
        bitmapWidth: Int,
        bitmapHeight: Int,
        viewportWidthPx: Float,
        viewportHeightPx: Float
    ) -> Float {
        if bitmapWidth <= 0 || bitmapHeight <= 0 || viewportWidthPx <= 0 || viewportHeightPx <= 0 {
            return 1
        }
        return max(
            viewportWidthPx / Float(bitmapWidth),
            viewportHeightPx / Float(bitmapHeight)
        )
    }

    public static func clampAspectPanOffset(
        offsetX: Float,
        offsetY: Float,
        bitmapWidth: Int,
        bitmapHeight: Int,
        viewportWidthPx: Float,
        viewportHeightPx: Float,
        zoom: Float
    ) -> (x: Float, y: Float) {
        if bitmapWidth <= 0 || bitmapHeight <= 0 || viewportWidthPx <= 0 || viewportHeightPx <= 0 {
            return (0, 0)
        }
        let scale = baseAspectFitScale(
            bitmapWidth: bitmapWidth,
            bitmapHeight: bitmapHeight,
            viewportWidthPx: viewportWidthPx,
            viewportHeightPx: viewportHeightPx
        ) * max(zoom, 1)
        let maxDx = max(0, (Float(bitmapWidth) * scale - viewportWidthPx) / 2)
        let maxDy = max(0, (Float(bitmapHeight) * scale - viewportHeightPx) / 2)
        return (min(max(offsetX, -maxDx), maxDx), min(max(offsetY, -maxDy), maxDy))
    }

    public static func computeAspectCropRect(
        bitmapWidth: Int,
        bitmapHeight: Int,
        viewportWidthPx: Float,
        viewportHeightPx: Float,
        zoom: Float,
        offsetX: Float,
        offsetY: Float
    ) -> CropRectPx {
        if bitmapWidth <= 0 || bitmapHeight <= 0 {
            return CropRectPx(left: 0, top: 0, width: 1, height: 1)
        }
        if viewportWidthPx <= 0 || viewportHeightPx <= 0 {
            return CropRectPx(left: 0, top: 0, width: bitmapWidth, height: bitmapHeight)
        }

        let effectiveZoom = max(zoom, 1)
        let scale = baseAspectFitScale(
            bitmapWidth: bitmapWidth,
            bitmapHeight: bitmapHeight,
            viewportWidthPx: viewportWidthPx,
            viewportHeightPx: viewportHeightPx
        ) * effectiveZoom
        let clamped = clampAspectPanOffset(
            offsetX: offsetX,
            offsetY: offsetY,
            bitmapWidth: bitmapWidth,
            bitmapHeight: bitmapHeight,
            viewportWidthPx: viewportWidthPx,
            viewportHeightPx: viewportHeightPx,
            zoom: effectiveZoom
        )

        let scaledW = Float(bitmapWidth) * scale
        let scaledH = Float(bitmapHeight) * scale
        let imgLeft = (viewportWidthPx - scaledW) / 2 + clamped.x
        let imgTop = (viewportHeightPx - scaledH) / 2 + clamped.y

        let rawLeft = min(max(Int((-imgLeft / scale).rounded()), 0), bitmapWidth - 1)
        let rawTop = min(max(Int((-imgTop / scale).rounded()), 0), bitmapHeight - 1)
        let cropWidth = min(max(Int((viewportWidthPx / scale).rounded()), 1), bitmapWidth - rawLeft)
        let cropHeight = min(max(Int((viewportHeightPx / scale).rounded()), 1), bitmapHeight - rawTop)

        return CropRectPx(left: rawLeft, top: rawTop, width: cropWidth, height: cropHeight)
    }
}
