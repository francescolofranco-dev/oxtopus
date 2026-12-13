import OxtopusCore
import SwiftUI

struct TipJarSheet: View {
    @Environment(\.oxtopusColors) private var c
    @Environment(\.dismiss) private var dismiss
    @State private var store = TipJarStore()
    let onTipCompleted: (TipTier) -> Void

    var body: some View {
        NavigationStack {
            VStack(spacing: 0) {
                if let completedTier = store.completedTier {
                    completionView(for: completedTier)
                } else {
                    catalogView
                }
                Spacer(minLength: 8)
            }
            .padding(.horizontal, 20)
            .padding(.top, 8)
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .background(c.card.ignoresSafeArea())
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Close") {
                        dismiss()
                    }
                }
            }
        }
        .task {
            await store.loadProducts()
        }
        .onChange(of: store.completedTier) { _, newTier in
            if let newTier {
                onTipCompleted(newTier)
            }
        }
    }

    private var catalogView: some View {
        VStack(spacing: 0) {
            ZStack {
                RoundedRectangle(cornerRadius: 16, style: .continuous)
                    .fill(c.mint)
                    .frame(width: 52, height: 52)
                Image(systemName: "cup.and.saucer.fill")
                    .font(.system(size: 22, weight: .semibold))
                    .foregroundStyle(c.primary)
            }
            .padding(.top, 8)

            Text("Buy me a coffee")
                .font(.system(size: 20, weight: .bold))
                .foregroundStyle(c.ink)
                .multilineTextAlignment(.center)
                .padding(.top, 14)

            Text("Oxtopus is free, ad-free, and built independently. If it's been helpful on your trips, you can leave an optional tip.")
                .font(.system(size: 14))
                .foregroundStyle(c.muted)
                .multilineTextAlignment(.center)
                .padding(.top, 8)
                .padding(.horizontal, 4)

            VStack(spacing: 10) {
                ForEach(store.offers) { offer in
                    tipOfferRow(offer)
                }
            }
            .padding(.top, 20)

            if store.isLoading {
                HStack(spacing: 8) {
                    ProgressView()
                        .controlSize(.small)
                        .tint(c.primary)
                    Text("Loading App Store prices…")
                        .font(.system(size: 12))
                        .foregroundStyle(c.muted)
                }
                .padding(.top, 14)
            } else if let statusMessage = store.statusMessage {
                VStack(spacing: 8) {
                    Text(statusMessage)
                        .font(.system(size: 12))
                        .foregroundStyle(c.muted)
                        .multilineTextAlignment(.center)

                    if store.offers.allSatisfy({ !$0.isStoreProductLoaded }) {
                        Button("Retry") {
                            Task {
                                await store.loadProducts()
                            }
                        }
                        .font(.system(size: 13, weight: .semibold))
                        .foregroundStyle(c.primary)
                        .buttonStyle(.plain)
                    }
                }
                .padding(.top, 14)
            }
        }
    }

    private func completionView(for tier: TipTier) -> some View {
        VStack(spacing: 0) {
            ZStack {
                RoundedRectangle(cornerRadius: 16, style: .continuous)
                    .fill(c.mint)
                    .frame(width: 56, height: 56)
                Image(systemName: "checkmark.circle.fill")
                    .font(.system(size: 26, weight: .semibold))
                    .foregroundStyle(c.primary)
            }
            .padding(.top, 16)

            Text("Thank you so much!")
                .font(.system(size: 20, weight: .bold))
                .foregroundStyle(c.ink)
                .multilineTextAlignment(.center)
                .padding(.top, 14)

            Text("Your \(tier.title.lowercased()) keeps Oxtopus fast, free, and ad-free for everyone.")
                .font(.system(size: 14))
                .foregroundStyle(c.muted)
                .multilineTextAlignment(.center)
                .padding(.top, 8)
                .padding(.horizontal, 6)

            OxtopusButton(title: "Done") {
                store.dismissCompletion()
                dismiss()
            }
            .padding(.top, 24)
        }
    }

    private func tipOfferRow(_ offer: TipProductOffer) -> some View {
        let highlighted = offer.tier.isHighlighted
        let isPurchasing = store.purchasingProductId == offer.tier.productId
        let isDisabled = store.purchasingProductId != nil || store.isLoading

        return Button {
            Task {
                await store.purchase(productId: offer.tier.productId)
            }
        } label: {
            HStack(spacing: 12) {
                VStack(alignment: .leading, spacing: 2) {
                    Text(offer.tier.title)
                        .font(.system(size: 14, weight: .bold))
                        .foregroundStyle(c.ink)
                    Text(offer.tier.subtitle)
                        .font(.system(size: 12))
                        .foregroundStyle(c.muted)
                        .multilineTextAlignment(.leading)
                }
                Spacer(minLength: 8)
                ZStack {
                    if isPurchasing {
                        ProgressView()
                            .controlSize(.small)
                            .tint(highlighted ? c.onPrimary : c.primary)
                    } else {
                        Text(offer.localizedPrice)
                            .font(.system(size: 13, weight: .bold))
                            .foregroundStyle(highlighted ? c.onPrimary : c.ink)
                    }
                }
                .padding(.horizontal, 12)
                .padding(.vertical, 7)
                .background(highlighted ? c.primary : c.card)
                .clipShape(RoundedRectangle(cornerRadius: 10, style: .continuous))
                .overlay(
                    RoundedRectangle(cornerRadius: 10, style: .continuous)
                        .stroke(highlighted ? Color.clear : c.line, lineWidth: 1)
                )
            }
            .padding(.horizontal, 14)
            .padding(.vertical, 12)
            .background(highlighted ? c.mint : c.bg)
            .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
            .overlay(
                RoundedRectangle(cornerRadius: 14, style: .continuous)
                    .stroke(highlighted ? c.primary : c.line, lineWidth: 1)
            )
        }
        .buttonStyle(.plain)
        .disabled(isDisabled)
    }
}
