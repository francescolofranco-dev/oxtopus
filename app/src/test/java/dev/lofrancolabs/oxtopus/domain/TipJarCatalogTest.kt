package dev.lofrancolabs.oxtopus.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TipJarCatalogTest {

    @Test
    fun `tiers have unique product ids in ascending order`() {
        assertEquals(3, TipJarCatalog.tiers.size)
        assertEquals(
            listOf(
                TipJarCatalog.PRODUCT_SMALL_COFFEE,
                TipJarCatalog.PRODUCT_MEDIUM_COFFEE,
                TipJarCatalog.PRODUCT_LARGE_COFFEE
            ),
            TipJarCatalog.productIds
        )
        assertEquals(3, TipJarCatalog.productIds.toSet().size)
    }

    @Test
    fun `middle tier is highlighted`() {
        val highlighted = TipJarCatalog.tiers.filter { it.isHighlighted }
        assertEquals(1, highlighted.size)
        assertEquals(TipJarCatalog.PRODUCT_MEDIUM_COFFEE, highlighted.first().productId)
    }

    @Test
    fun `tierForProductId returns matching tier or null`() {
        assertEquals("Small coffee", TipJarCatalog.tierForProductId(TipJarCatalog.PRODUCT_SMALL_COFFEE)?.title)
        assertEquals("Large coffee", TipJarCatalog.tierForProductId(TipJarCatalog.PRODUCT_MEDIUM_COFFEE)?.title)
        assertEquals("Coffee for the trip", TipJarCatalog.tierForProductId(TipJarCatalog.PRODUCT_LARGE_COFFEE)?.title)
        assertNull(TipJarCatalog.tierForProductId("dev.lofrancolabs.oxtopus.tip.unknown"))
    }

    @Test
    fun `resolveOffers uses fallback prices when store map is empty`() {
        val offers = TipJarCatalog.resolveOffers(emptyMap())
        assertEquals(3, offers.size)
        assertEquals(listOf("€1.99", "€4.99", "€9.99"), offers.map { it.localizedPrice })
        assertTrue(offers.none { it.isStoreProductLoaded })
    }

    @Test
    fun `resolveOffers overrides loaded store prices and keeps fallback for missing ones`() {
        val offers = TipJarCatalog.resolveOffers(
            mapOf(
                TipJarCatalog.PRODUCT_SMALL_COFFEE to "$1.99",
                TipJarCatalog.PRODUCT_MEDIUM_COFFEE to "  ",
                TipJarCatalog.PRODUCT_LARGE_COFFEE to "$9.99"
            )
        )
        assertEquals("$1.99", offers[0].localizedPrice)
        assertTrue(offers[0].isStoreProductLoaded)

        assertEquals("€4.99", offers[1].localizedPrice)
        assertFalse(offers[1].isStoreProductLoaded)

        assertEquals("$9.99", offers[2].localizedPrice)
        assertTrue(offers[2].isStoreProductLoaded)
    }
}
