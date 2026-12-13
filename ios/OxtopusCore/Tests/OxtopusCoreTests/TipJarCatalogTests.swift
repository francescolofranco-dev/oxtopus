import XCTest
@testable import OxtopusCore

final class TipJarCatalogTests: XCTestCase {

    func testTiersHaveUniqueProductIdsInOrder() {
        XCTAssertEqual(TipJarCatalog.tiers.count, 3)
        XCTAssertEqual(
            TipJarCatalog.productIds,
            [
                TipJarCatalog.productSmallCoffee,
                TipJarCatalog.productMediumCoffee,
                TipJarCatalog.productLargeCoffee
            ]
        )
        XCTAssertEqual(Set(TipJarCatalog.productIds).count, 3)
    }

    func testMiddleTierIsHighlighted() {
        let highlighted = TipJarCatalog.tiers.filter(\.isHighlighted)
        XCTAssertEqual(highlighted.count, 1)
        XCTAssertEqual(highlighted.first?.productId, TipJarCatalog.productMediumCoffee)
    }

    func testTierForProductIdReturnsMatchOrNil() {
        XCTAssertEqual(TipJarCatalog.tier(for: TipJarCatalog.productSmallCoffee)?.title, "Small coffee")
        XCTAssertEqual(TipJarCatalog.tier(for: TipJarCatalog.productMediumCoffee)?.title, "Large coffee")
        XCTAssertEqual(TipJarCatalog.tier(for: TipJarCatalog.productLargeCoffee)?.title, "Coffee for the trip")
        XCTAssertNil(TipJarCatalog.tier(for: "dev.lofrancolabs.oxtopus.tip.unknown"))
    }

    func testResolveOffersUsesFallbacksWhenEmpty() {
        let offers = TipJarCatalog.resolveOffers(storePricesByProductId: [:])
        XCTAssertEqual(offers.count, 3)
        XCTAssertEqual(offers.map(\.localizedPrice), ["€1.99", "€4.99", "€9.99"])
        XCTAssertTrue(offers.allSatisfy { !$0.isStoreProductLoaded })
    }

    func testResolveOffersOverridesLoadedPricesAndKeepsMissingFallbacks() {
        let offers = TipJarCatalog.resolveOffers(storePricesByProductId: [
            TipJarCatalog.productSmallCoffee: "$1.99",
            TipJarCatalog.productMediumCoffee: "  ",
            TipJarCatalog.productLargeCoffee: "$9.99"
        ])

        XCTAssertEqual(offers[0].localizedPrice, "$1.99")
        XCTAssertTrue(offers[0].isStoreProductLoaded)

        XCTAssertEqual(offers[1].localizedPrice, "€4.99")
        XCTAssertFalse(offers[1].isStoreProductLoaded)

        XCTAssertEqual(offers[2].localizedPrice, "$9.99")
        XCTAssertTrue(offers[2].isStoreProductLoaded)
    }
}
