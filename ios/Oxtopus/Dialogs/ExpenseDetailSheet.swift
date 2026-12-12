import OxtopusCore
import SwiftUI
import UIKit

struct ExpenseDetailSheet: View {
    @Environment(\.oxtopusColors) private var c
    let item: ActivityItemUiModel
    let currency: CurrencyOption
    let onDismiss: () -> Void
    let onEdit: () -> Void
    let onDelete: () -> Void
    let onClickMember: (Member) -> Void

    @State private var showDeleteConfirm = false
    @State private var showReceiptLightbox = false

    private var formattedDate: String {
        let date = Date(timeIntervalSince1970: TimeInterval(item.createdAtEpochMs) / 1000.0)
        let df = DateFormatter()
        df.dateStyle = .medium
        df.timeStyle = .short
        return df.string(from: date)
    }

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 16) {
                    HStack(spacing: 12) {
                        CategoryTile(
                            iconKey: item.isSettlement ? .check : .receipt,
                            colorTheme: .mint,
                            size: 46,
                            customPhotoPath: item.isSettlement ? nil : item.receiptPhotoPath
                        )
                        VStack(alignment: .leading, spacing: 2) {
                            Text(item.description)
                                .font(.system(size: 18, weight: .bold))
                                .foregroundStyle(c.ink)
                            Text("\(item.groupName) · \(formattedDate)")
                                .font(.system(size: 13))
                                .foregroundStyle(c.muted)
                        }
                        Spacer()
                    }

                    VStack(alignment: .leading, spacing: 4) {
                        Text(item.isSettlement ? "Settlement amount" : "Total expense (\(item.splitType.label))")
                            .font(.system(size: 12))
                            .foregroundStyle(c.muted)
                        Text(CurrencyFormatter.format(item.totalAmountCents, currency: currency))
                            .font(.system(size: 26, weight: .heavy))
                            .foregroundStyle(c.primary)
                        Text(item.paidByLabel)
                            .font(.system(size: 13, weight: .semibold))
                            .foregroundStyle(c.ink)
                    }
                    .padding(16)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .background(c.mint)
                    .clipShape(RoundedRectangle(cornerRadius: 18, style: .continuous))
                    .overlay(
                        RoundedRectangle(cornerRadius: 18, style: .continuous)
                            .stroke(c.mintBorder, lineWidth: 1)
                    )

                    if !item.notes.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
                        Text(item.notes)
                            .font(.system(size: 13))
                            .foregroundStyle(c.muted)
                    }

                    if !item.isSettlement, let receiptPath = item.receiptPhotoPath, !receiptPath.isEmpty {
                        VStack(alignment: .leading, spacing: 8) {
                            Text("Receipt")
                                .font(.system(size: 12, weight: .bold))
                                .foregroundStyle(c.muted)
                            Button {
                                showReceiptLightbox = true
                            } label: {
                                VStack(alignment: .leading, spacing: 8) {
                                    if let uiImage = UIImage(contentsOfFile: receiptPath) {
                                        Image(uiImage: uiImage)
                                            .resizable()
                                            .scaledToFill()
                                            .frame(maxWidth: .infinity)
                                            .frame(maxHeight: 190)
                                            .clipped()
                                            .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                                    }
                                    Text("Tap to inspect & zoom receipt")
                                        .font(.system(size: 12, weight: .semibold))
                                        .foregroundStyle(c.primary)
                                }
                                .padding(10)
                                .background(c.bg)
                                .clipShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
                                .overlay(
                                    RoundedRectangle(cornerRadius: 16, style: .continuous)
                                        .stroke(c.line, lineWidth: 1)
                                )
                            }
                            .buttonStyle(.plain)
                        }
                    }

                    VStack(alignment: .leading, spacing: 8) {
                        Text(item.isSettlement ? "Received by" : "Split breakdown")
                            .font(.system(size: 12, weight: .bold))
                            .foregroundStyle(c.muted)
                        CardListContainer(cornerRadius: 16) {
                            ForEach(Array(item.shares.enumerated()), id: \.element.id) { idx, share in
                                if idx > 0 {
                                    Divider().overlay(c.line)
                                }
                                Button {
                                    onClickMember(share.member)
                                } label: {
                                    HStack(spacing: 10) {
                                        MemberAvatar(
                                            initials: share.member.initials,
                                            colorTheme: share.member.avatarColorKey,
                                            size: 28,
                                            avatarPhotoPath: share.member.avatarPhotoPath
                                        )
                                        Text(share.member.isCurrentUser ? ProfileHelper.formatCurrentUserLabel(share.member.firstName) : share.member.name)
                                            .font(.system(size: 14, weight: .medium))
                                            .foregroundStyle(c.ink)
                                        Spacer()
                                        Text(CurrencyFormatter.format(share.owedAmountCents, currency: currency))
                                            .font(.system(size: 14, weight: .bold))
                                            .foregroundStyle(c.ink)
                                    }
                                    .padding(.horizontal, 14)
                                    .padding(.vertical, 11)
                                }
                                .buttonStyle(.plain)
                            }
                        }
                    }

                    HStack(spacing: 10) {
                        OxtopusButton(title: "Delete", iconSystemName: "trash", isSecondary: true) {
                            showDeleteConfirm = true
                        }
                        if !item.isSettlement {
                            OxtopusButton(title: "Edit", iconSystemName: "pencil", action: onEdit)
                        } else {
                            OxtopusButton(title: "Close", action: onDismiss)
                        }
                    }
                }
                .padding(20)
            }
            .background(c.card.ignoresSafeArea())
            .navigationTitle(item.isSettlement ? "Settlement" : "Expense")
            .navigationBarTitleDisplayMode(.inline)
            .alert(item.isSettlement ? "Delete settlement?" : "Delete expense?", isPresented: $showDeleteConfirm) {
                Button("Delete", role: .destructive, action: onDelete)
                Button("Cancel", role: .cancel) {}
            } message: {
                Text("Delete \"\(item.description)\" (\(CurrencyFormatter.format(item.totalAmountCents, currency: currency)))? This cannot be undone.")
            }
            .fullScreenCover(isPresented: $showReceiptLightbox) {
                if let receiptPath = item.receiptPhotoPath {
                    ReceiptLightboxView(imagePath: receiptPath, title: item.description) {
                        showReceiptLightbox = false
                    }
                }
            }
        }
        .presentationDragIndicator(.visible)
        .presentationBackground(c.card)
    }
}
