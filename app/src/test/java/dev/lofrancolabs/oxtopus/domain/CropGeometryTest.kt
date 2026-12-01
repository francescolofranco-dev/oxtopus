package dev.lofrancolabs.oxtopus.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CropGeometryTest {

    @Test
    fun computeSourceCropRect_centeredPortrait_cropsMiddleSquare() {
        val rect = CropGeometry.computeSourceCropRect(
            bitmapWidth = 1000,
            bitmapHeight = 2000,
            viewportPx = 500f,
            zoom = 1f,
            offsetX = 0f,
            offsetY = 0f
        )
        assertEquals(CropRectPx(left = 0, top = 500, width = 1000, height = 1000), rect)
    }

    @Test
    fun computeSourceCropRect_centeredLandscape_cropsMiddleSquare() {
        val rect = CropGeometry.computeSourceCropRect(
            bitmapWidth = 2000,
            bitmapHeight = 1000,
            viewportPx = 500f,
            zoom = 1f,
            offsetX = 0f,
            offsetY = 0f
        )
        assertEquals(CropRectPx(left = 500, top = 0, width = 1000, height = 1000), rect)
    }

    @Test
    fun computeSourceCropRect_zoom2x_cropsHalfSideCentered() {
        val rect = CropGeometry.computeSourceCropRect(
            bitmapWidth = 1000,
            bitmapHeight = 1000,
            viewportPx = 500f,
            zoom = 2f,
            offsetX = 0f,
            offsetY = 0f
        )
        assertEquals(CropRectPx(left = 250, top = 250, width = 500, height = 500), rect)
    }

    @Test
    fun computeSourceCropRect_excessivePan_clampsWithinBitmapBounds() {
        val rect = CropGeometry.computeSourceCropRect(
            bitmapWidth = 1200,
            bitmapHeight = 800,
            viewportPx = 400f,
            zoom = 2f,
            offsetX = 10_000f,
            offsetY = -10_000f
        )
        assertTrue(rect.left >= 0)
        assertTrue(rect.top >= 0)
        assertTrue(rect.left + rect.width <= 1200)
        assertTrue(rect.top + rect.height <= 800)
        assertEquals(rect.width, rect.height)
        assertEquals(400, rect.width)
    }

    @Test
    fun fitInsideStageScale_fitsFullPortraitReceiptInsideStage() {
        val scale = CropGeometry.fitInsideStageScale(
            bitmapWidth = 1000,
            bitmapHeight = 2000,
            stageWidthPx = 800f,
            stageHeightPx = 1000f
        )
        assertEquals(0.5f, scale, 0.0001f)
    }

    @Test
    fun computeNormalizedCropRect_fullBoundsReturnsFullBitmap() {
        val rect = CropGeometry.computeNormalizedCropRect(
            bitmapWidth = 1080,
            bitmapHeight = 1920,
            leftNorm = 0f,
            topNorm = 0f,
            rightNorm = 1f,
            bottomNorm = 1f
        )
        assertEquals(CropRectPx(left = 0, top = 0, width = 1080, height = 1920), rect)
    }

    @Test
    fun computeNormalizedCropRect_trimmedMarginsAndInvertedInputsClampSafely() {
        val trimmed = CropGeometry.computeNormalizedCropRect(
            bitmapWidth = 1000,
            bitmapHeight = 2000,
            leftNorm = 0.1f,
            topNorm = 0.25f,
            rightNorm = 0.9f,
            bottomNorm = 0.75f
        )
        assertEquals(CropRectPx(left = 100, top = 500, width = 800, height = 1000), trimmed)

        val clamped = CropGeometry.computeNormalizedCropRect(
            bitmapWidth = 1000,
            bitmapHeight = 1000,
            leftNorm = 1.4f,
            topNorm = -0.2f,
            rightNorm = 0.5f,
            bottomNorm = 1.5f
        )
        assertTrue(clamped.left in 0 until 1000)
        assertTrue(clamped.top in 0 until 1000)
        assertTrue(clamped.width >= 1)
        assertTrue(clamped.height >= 1)
        assertTrue(clamped.left + clamped.width <= 1000)
        assertTrue(clamped.top + clamped.height <= 1000)
    }

    @Test
    fun computeAspectCropRect_portraitImageOnWideBanner_cropsCenteredBand() {
        val rect = CropGeometry.computeAspectCropRect(
            bitmapWidth = 1000,
            bitmapHeight = 2000,
            viewportWidthPx = 800f,
            viewportHeightPx = 500f,
            zoom = 1f,
            offsetX = 0f,
            offsetY = 0f
        )
        assertEquals(CropRectPx(left = 0, top = 688, width = 1000, height = 625), rect)
    }

    @Test
    fun computeAspectCropRect_wideImageAndClampedPan_cropsSafelyWithinBounds() {
        val wideCentered = CropGeometry.computeAspectCropRect(
            bitmapWidth = 2000,
            bitmapHeight = 800,
            viewportWidthPx = 800f,
            viewportHeightPx = 500f,
            zoom = 1f,
            offsetX = 0f,
            offsetY = 0f
        )
        assertEquals(CropRectPx(left = 360, top = 0, width = 1280, height = 800), wideCentered)

        val pannedZoomed = CropGeometry.computeAspectCropRect(
            bitmapWidth = 1600,
            bitmapHeight = 1000,
            viewportWidthPx = 800f,
            viewportHeightPx = 500f,
            zoom = 2f,
            offsetX = 10_000f,
            offsetY = -10_000f
        )
        assertTrue(pannedZoomed.left >= 0)
        assertTrue(pannedZoomed.top >= 0)
        assertTrue(pannedZoomed.left + pannedZoomed.width <= 1600)
        assertTrue(pannedZoomed.top + pannedZoomed.height <= 1000)
        assertEquals(800, pannedZoomed.width)
        assertEquals(500, pannedZoomed.height)
    }
}
