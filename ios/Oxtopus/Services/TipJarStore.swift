import Foundation
import Observation
import OxtopusCore
import StoreKit

@MainActor
@Observable
final class TipJarStore {
    private(set) var isLoading: Bool = true
    private(set) var offers: [TipProductOffer] = TipJarCatalog.resolveOffers(storePricesByProductId: [:])
    private(set) var purchasingProductId: String? = nil
    private(set) var statusMessage: String? = nil
    private(set) var completedTier: TipTier? = nil

    private var productsById: [String: Product] = [:]
    nonisolated(unsafe) private var updatesTask: Task<Void, Never>?

    init() {
        updatesTask = Task { [weak self] in
            for await result in Transaction.updates {
                guard let self else { return }
                await self.handleTransactionUpdate(result)
            }
        }
    }

    deinit {
        updatesTask?.cancel()
    }

    func loadProducts() async {
        isLoading = true
        statusMessage = nil
        do {
            let products = try await Product.products(for: TipJarCatalog.productIds)
            var loadedMap: [String: Product] = [:]
            var priceMap: [String: String] = [:]
            for product in products {
                loadedMap[product.id] = product
                priceMap[product.id] = product.displayPrice
            }
            productsById = loadedMap
            offers = TipJarCatalog.resolveOffers(storePricesByProductId: priceMap)
            if products.isEmpty {
                statusMessage = "Tip options aren't live on the App Store yet. Please try again later."
            }
        } catch {
            statusMessage = "Couldn't reach the App Store. Check your connection and try again."
        }
        isLoading = false
    }

    func purchase(productId: String) async {
        guard let product = productsById[productId] else {
            statusMessage = "Tip options aren't live on the App Store yet. Please try again later."
            return
        }

        purchasingProductId = productId
        statusMessage = nil

        do {
            let result = try await product.purchase()
            switch result {
            case .success(let verification):
                switch verification {
                case .verified(let transaction):
                    await transaction.finish()
                    completedTier = TipJarCatalog.tier(for: transaction.productID) ?? TipJarCatalog.tier(for: productId)
                case .unverified:
                    statusMessage = "Could not verify this purchase with the App Store."
                }
            case .userCancelled:
                break
            case .pending:
                statusMessage = "Your tip is pending approval in the App Store. Thank you!"
            @unknown default:
                statusMessage = "Purchase could not be completed. Please try again."
            }
        } catch {
            statusMessage = "Purchase could not be completed. Please try again."
        }

        purchasingProductId = nil
    }

    func dismissCompletion() {
        completedTier = nil
    }

    private func handleTransactionUpdate(_ result: VerificationResult<Transaction>) async {
        guard case .verified(let transaction) = result,
              TipJarCatalog.tier(for: transaction.productID) != nil else {
            return
        }
        await transaction.finish()
        if completedTier == nil {
            completedTier = TipJarCatalog.tier(for: transaction.productID)
        }
    }
}
