package dev.lofrancolabs.oxtopus.domain

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class CropRectPx(
    val left: Int,
    val top: Int,
    val width: Int,
    val height: Int
)

object CropGeometry {

    fun baseFitScale(bitmapWidth: Int, bitmapHeight: Int, viewportPx: Float): Float {
        if (bitmapWidth <= 0 || bitmapHeight <= 0 || viewportPx <= 0f) return 1f
        return max(viewportPx / bitmapWidth.toFloat(), viewportPx / bitmapHeight.toFloat())
    }

    fun clampPanOffset(
        offsetX: Float,
        offsetY: Float,
        bitmapWidth: Int,
        bitmapHeight: Int,
        viewportPx: Float,
        zoom: Float
    ): Pair<Float, Float> {
        if (bitmapWidth <= 0 || bitmapHeight <= 0 || viewportPx <= 0f) return 0f to 0f
        val scale = baseFitScale(bitmapWidth, bitmapHeight, viewportPx) * zoom.coerceAtLeast(1f)
        val maxDx = max(0f, (bitmapWidth * scale - viewportPx) / 2f)
        val maxDy = max(0f, (bitmapHeight * scale - viewportPx) / 2f)
        return offsetX.coerceIn(-maxDx, maxDx) to offsetY.coerceIn(-maxDy, maxDy)
    }

    fun computeSourceCropRect(
        bitmapWidth: Int,
        bitmapHeight: Int,
        viewportPx: Float,
        zoom: Float,
        offsetX: Float,
        offsetY: Float
    ): CropRectPx {
        if (bitmapWidth <= 0 || bitmapHeight <= 0) return CropRectPx(0, 0, 1, 1)
        if (viewportPx <= 0f) {
            val side = min(bitmapWidth, bitmapHeight).coerceAtLeast(1)
            return CropRectPx((bitmapWidth - side) / 2, (bitmapHeight - side) / 2, side, side)
        }

        val effectiveZoom = zoom.coerceAtLeast(1f)
        val scale = baseFitScale(bitmapWidth, bitmapHeight, viewportPx) * effectiveZoom
        val (clampedX, clampedY) = clampPanOffset(
            offsetX = offsetX,
            offsetY = offsetY,
            bitmapWidth = bitmapWidth,
            bitmapHeight = bitmapHeight,
            viewportPx = viewportPx,
            zoom = effectiveZoom
        )

        val scaledW = bitmapWidth * scale
        val scaledH = bitmapHeight * scale
        val imgLeft = (viewportPx - scaledW) / 2f + clampedX
        val imgTop = (viewportPx - scaledH) / 2f + clampedY

        val rawLeft = (-imgLeft / scale).roundToInt().coerceIn(0, bitmapWidth - 1)
        val rawTop = (-imgTop / scale).roundToInt().coerceIn(0, bitmapHeight - 1)
        val maxSide = min(bitmapWidth - rawLeft, bitmapHeight - rawTop).coerceAtLeast(1)
        val side = (viewportPx / scale).roundToInt().coerceIn(1, maxSide)

        return CropRectPx(
            left = rawLeft,
            top = rawTop,
            width = side,
            height = side
        )
    }

    fun fitInsideStageScale(
        bitmapWidth: Int,
        bitmapHeight: Int,
        stageWidthPx: Float,
        stageHeightPx: Float
    ): Float {
        if (bitmapWidth <= 0 || bitmapHeight <= 0 || stageWidthPx <= 0f || stageHeightPx <= 0f) {
            return 1f
        }
        return min(stageWidthPx / bitmapWidth.toFloat(), stageHeightPx / bitmapHeight.toFloat())
    }

    fun computeNormalizedCropRect(
        bitmapWidth: Int,
        bitmapHeight: Int,
        leftNorm: Float,
        topNorm: Float,
        rightNorm: Float,
        bottomNorm: Float
    ): CropRectPx {
        if (bitmapWidth <= 0 || bitmapHeight <= 0) return CropRectPx(0, 0, 1, 1)

        val l = min(leftNorm, rightNorm).coerceIn(0f, 1f)
        val r = max(leftNorm, rightNorm).coerceIn(0f, 1f)
        val t = min(topNorm, bottomNorm).coerceIn(0f, 1f)
        val b = max(topNorm, bottomNorm).coerceIn(0f, 1f)

        val leftPx = (l * bitmapWidth).roundToInt().coerceIn(0, bitmapWidth - 1)
        val topPx = (t * bitmapHeight).roundToInt().coerceIn(0, bitmapHeight - 1)
        val rightPx = (r * bitmapWidth).roundToInt().coerceIn(leftPx + 1, bitmapWidth)
        val bottomPx = (b * bitmapHeight).roundToInt().coerceIn(topPx + 1, bitmapHeight)

        return CropRectPx(
            left = leftPx,
            top = topPx,
            width = (rightPx - leftPx).coerceAtLeast(1),
            height = (bottomPx - topPx).coerceAtLeast(1)
        )
    }
}
