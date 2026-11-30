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
}
