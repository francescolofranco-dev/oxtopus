package dev.lofrancolabs.oxtopus.domain

data class TipTier(
    val productId: String,
    val title: String,
    val subtitle: String,
    val fallbackPrice: String,
    val isHighlighted: Boolean = false
)

data class TipProductOffer(
    val tier: TipTier,
    val localizedPrice: String,
    val isStoreProductLoaded: Boolean
)

object TipJarCatalog {
    const val PRODUCT_SMALL_COFFEE = "dev.lofrancolabs.oxtopus.tip.small"
    const val PRODUCT_MEDIUM_COFFEE = "dev.lofrancolabs.oxtopus.tip.medium"
    const val PRODUCT_LARGE_COFFEE = "dev.lofrancolabs.oxtopus.tip.large"

    val tiers: List<TipTier> = listOf(
        TipTier(
            productId = PRODUCT_SMALL_COFFEE,
            title = "Small coffee",
            subtitle = "A quick espresso to keep Oxtopus running",
            fallbackPrice = "€1.99",
            isHighlighted = false
        ),
        TipTier(
            productId = PRODUCT_MEDIUM_COFFEE,
            title = "Large coffee",
            subtitle = "Fuel a new feature or bug fix",
            fallbackPrice = "€4.99",
            isHighlighted = true
        ),
        TipTier(
            productId = PRODUCT_LARGE_COFFEE,
            title = "Coffee for the trip",
            subtitle = "Help cover cloud sync & hosting for everyone",
            fallbackPrice = "€9.99",
            isHighlighted = false
        )
    )

    val productIds: List<String> = tiers.map { it.productId }

    fun tierForProductId(productId: String): TipTier? =
        tiers.firstOrNull { it.productId == productId }

    fun resolveOffers(storePricesByProductId: Map<String, String>): List<TipProductOffer> =
        tiers.map { tier ->
            val storePrice = storePricesByProductId[tier.productId]?.trim().orEmpty()
            if (storePrice.isNotEmpty()) {
                TipProductOffer(
                    tier = tier,
                    localizedPrice = storePrice,
                    isStoreProductLoaded = true
                )
            } else {
                TipProductOffer(
                    tier = tier,
                    localizedPrice = tier.fallbackPrice,
                    isStoreProductLoaded = false
                )
            }
        }
}
