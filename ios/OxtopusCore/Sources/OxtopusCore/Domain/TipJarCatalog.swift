import Foundation

public struct TipTier: Equatable, Hashable, Identifiable, Sendable {
    public let productId: String
    public let title: String
    public let subtitle: String
    public let fallbackPrice: String
    public let isHighlighted: Bool

    public var id: String { productId }

    public init(
        productId: String,
        title: String,
        subtitle: String,
        fallbackPrice: String,
        isHighlighted: Bool = false
    ) {
        self.productId = productId
        self.title = title
        self.subtitle = subtitle
        self.fallbackPrice = fallbackPrice
        self.isHighlighted = isHighlighted
    }
}

public struct TipProductOffer: Equatable, Identifiable, Sendable {
    public let tier: TipTier
    public let localizedPrice: String
    public let isStoreProductLoaded: Bool

    public var id: String { tier.productId }

    public init(
        tier: TipTier,
        localizedPrice: String,
        isStoreProductLoaded: Bool
    ) {
        self.tier = tier
        self.localizedPrice = localizedPrice
        self.isStoreProductLoaded = isStoreProductLoaded
    }
}

public enum TipJarCatalog {
    public static let productSmallCoffee = "dev.lofrancolabs.oxtopus.tip.small"
    public static let productMediumCoffee = "dev.lofrancolabs.oxtopus.tip.medium"
    public static let productLargeCoffee = "dev.lofrancolabs.oxtopus.tip.large"

    public static let tiers: [TipTier] = [
        TipTier(
            productId: productSmallCoffee,
            title: "Small coffee",
            subtitle: "A quick espresso to keep Oxtopus running",
            fallbackPrice: "€1.99",
            isHighlighted: false
        ),
        TipTier(
            productId: productMediumCoffee,
            title: "Large coffee",
            subtitle: "Fuel a new feature or bug fix",
            fallbackPrice: "€4.99",
            isHighlighted: true
        ),
        TipTier(
            productId: productLargeCoffee,
            title: "Coffee for the trip",
            subtitle: "Help cover cloud sync & hosting for everyone",
            fallbackPrice: "€9.99",
            isHighlighted: false
        )
    ]

    public static let productIds: [String] = tiers.map(\.productId)

    public static func tier(for productId: String) -> TipTier? {
        tiers.first { $0.productId == productId }
    }

    public static func resolveOffers(storePricesByProductId: [String: String]) -> [TipProductOffer] {
        tiers.map { tier in
            let storePrice = (storePricesByProductId[tier.productId] ?? "")
                .trimmingCharacters(in: .whitespacesAndNewlines)
            if !storePrice.isEmpty {
                return TipProductOffer(
                    tier: tier,
                    localizedPrice: storePrice,
                    isStoreProductLoaded: true
                )
            } else {
                return TipProductOffer(
                    tier: tier,
                    localizedPrice: tier.fallbackPrice,
                    isStoreProductLoaded: false
                )
            }
        }
    }
}
