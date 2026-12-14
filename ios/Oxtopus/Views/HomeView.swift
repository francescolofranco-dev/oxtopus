import OxtopusCore
import SwiftUI
import UIKit

private enum HomeTripFilter {
    case open
    case settled
}

struct HomeView: View {
    @Environment(\.oxtopusColors) private var c
    let uiState: OxtopusUiState
    let onOpenTrip: (Int64) -> Void
    let onAddExpenseInTrip: (Int64) -> Void
    let onShareTrip: (Int64) -> Void
    let onNewTrip: () -> Void
    let onJoinByLink: () -> Void
    let onOpenOnboardingWizard: () -> Void

    @State private var selectedFilter: HomeTripFilter = .open
    @State private var hasInitializedFilter = false

    var body: some View {
        let activeTrips = uiState.activeGroups
        let settledTrips = uiState.settledGroups
        let hasAnyTrips = !uiState.groups.isEmpty

        VStack(alignment: .leading, spacing: 14) {
            // Segmented control
            HStack(spacing: 4) {
                filterPill(title: "Open (\(activeTrips.count))", selected: selectedFilter == .open) {
                    selectedFilter = .open
                }
                filterPill(title: "Settled (\(settledTrips.count))", selected: selectedFilter == .settled) {
                    selectedFilter = .settled
                }
            }
            .padding(4)
            .background(c.card)
            .clipShape(Capsule())
            .overlay(Capsule().stroke(c.line, lineWidth: 1))

            if !hasAnyTrips {
                CardListContainer {
                    VStack(spacing: 10) {
                        if selectedFilter == .open {
                            ZStack {
                                RoundedRectangle(cornerRadius: 16, style: .continuous)
                                    .fill(c.mint)
                                    .frame(width: 52, height: 52)
                                Image(systemName: "airplane")
                                    .font(.system(size: 22, weight: .semibold))
                                    .foregroundStyle(c.primary)
                            }
                            Text("Split trip expenses via link")
                                .font(.system(size: 17, weight: .bold))
                                .foregroundStyle(c.ink)
                                .multilineTextAlignment(.center)
                            Text("Create a trip, share your invite link with friends, and track shared expenses together — no account needed.")
                                .font(.system(size: 14))
                                .foregroundStyle(c.muted)
                                .multilineTextAlignment(.center)
                        } else {
                            Text("No settled trips yet")
                                .font(.system(size: 17, weight: .bold))
                                .foregroundStyle(c.ink)
                                .multilineTextAlignment(.center)
                            Text("Once all balances in a trip are settled up, it will appear here.")
                                .font(.system(size: 14))
                                .foregroundStyle(c.muted)
                                .multilineTextAlignment(.center)
                        }
                    }
                    .padding(24)
                    .frame(maxWidth: .infinity)
                }

                HStack(spacing: 10) {
                    OxtopusButton(title: "New trip", iconSystemName: "plus", action: onNewTrip)
                    OxtopusButton(title: "Join via link", iconSystemName: "link", isSecondary: true, action: onJoinByLink)
                }

                HStack {
                    Spacer()
                    Button(action: onOpenOnboardingWizard) {
                        HStack(spacing: 7) {
                            Image(systemName: "book.fill")
                                .font(.system(size: 13, weight: .semibold))
                            Text("How Oxtopus works")
                                .font(.system(size: 13, weight: .semibold))
                        }
                        .foregroundStyle(c.primary)
                        .padding(.horizontal, 16)
                        .padding(.vertical, 9)
                        .background(c.card)
                        .clipShape(Capsule())
                        .overlay(Capsule().stroke(c.line, lineWidth: 1))
                    }
                    .buttonStyle(.plain)
                    Spacer()
                }
            } else {
                switch selectedFilter {
                case .open:
                    if !activeTrips.isEmpty {
                        VStack(spacing: 14) {
                            ForEach(activeTrips) { trip in
                                SleekTripCard(
                                    trip: trip,
                                    onClick: { onOpenTrip(trip.id) },
                                    onAddExpense: { onAddExpenseInTrip(trip.id) },
                                    onInviteLink: { onShareTrip(trip.id) }
                                )
                            }
                        }
                    } else {
                        CardListContainer {
                            VStack(alignment: .leading, spacing: 6) {
                                Text("No open trips")
                                    .font(.system(size: 17, weight: .bold))
                                    .foregroundStyle(c.ink)
                                Text("All your trips are settled. Tap New trip below to start another.")
                                    .font(.system(size: 14))
                                    .foregroundStyle(c.muted)
                            }
                            .padding(22)
                            .frame(maxWidth: .infinity, alignment: .leading)
                        }
                    }

                case .settled:
                    if !settledTrips.isEmpty {
                        VStack(spacing: 12) {
                            ForEach(settledTrips) { trip in
                                SettledTripCard(trip: trip) {
                                    onOpenTrip(trip.id)
                                }
                            }
                        }
                    } else {
                        CardListContainer {
                            VStack(alignment: .leading, spacing: 6) {
                                Text("No settled trips yet")
                                    .font(.system(size: 17, weight: .bold))
                                    .foregroundStyle(c.ink)
                                Text("Once all balances in a trip are settled up, it will appear here.")
                                    .font(.system(size: 14))
                                    .foregroundStyle(c.muted)
                            }
                            .padding(22)
                            .frame(maxWidth: .infinity, alignment: .leading)
                        }
                    }
                }

                HStack {
                    Spacer()
                    Button(action: onJoinByLink) {
                        HStack(spacing: 7) {
                            Image(systemName: "link")
                                .font(.system(size: 13, weight: .semibold))
                            Text("Join a trip via link")
                                .font(.system(size: 13, weight: .semibold))
                        }
                        .foregroundStyle(c.primary)
                        .padding(.horizontal, 16)
                        .padding(.vertical, 9)
                        .background(c.card)
                        .clipShape(Capsule())
                        .overlay(Capsule().stroke(c.line, lineWidth: 1))
                    }
                    .buttonStyle(.plain)
                    Spacer()
                }
                .padding(.top, 4)
                .padding(.bottom, 76)
            }
        }
        .onAppear {
            if !hasInitializedFilter {
                hasInitializedFilter = true
                if activeTrips.isEmpty && !settledTrips.isEmpty {
                    selectedFilter = .settled
                }
            }
        }
    }

    private func filterPill(title: String, selected: Bool, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Text(title)
                .font(.system(size: 13, weight: .bold))
                .foregroundStyle(selected ? c.onPrimary : c.muted)
                .padding(.horizontal, 15)
                .padding(.vertical, 7)
                .background(selected ? c.primary : Color.clear)
                .clipShape(Capsule())
        }
        .buttonStyle(.plain)
    }
}

private struct SleekTripCard: View {
    @Environment(\.oxtopusColors) private var c
    let trip: GroupSummary
    let onClick: () -> Void
    let onAddExpense: () -> Void
    let onInviteLink: () -> Void

    private var entryLabel: String {
        if trip.expenseCount <= 0 { return "Open" }
        if trip.expenseCount == 1 { return "1 entry" }
        return "\(trip.expenseCount) entries"
    }

    var body: some View {
        let currency = trip.currency
        let isSolo = trip.members.count <= 1
        let netCents = trip.owedToYouCents - trip.youOweCents

        VStack(spacing: 0) {
            Button(action: onClick) {
                VStack(spacing: 0) {
                    ZStack {
                        LinearGradient(
                            colors: [Color(hex: 0x102A1E), Color(hex: 0x1F5F3D), Color(hex: 0x133323)],
                            startPoint: .topLeading,
                            endPoint: .bottomTrailing
                        )

                        if let path = trip.customPhotoPath, !path.isEmpty, let uiImage = UIImage(contentsOfFile: path) {
                            Color.clear
                                .overlay {
                                    Image(uiImage: uiImage)
                                        .resizable()
                                        .scaledToFill()
                                }
                                .clipped()
                        } else {
                            Image(systemName: "airplane")
                                .font(.system(size: 52))
                                .foregroundStyle(Color.white.opacity(0.14))
                                .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topTrailing)
                                .padding(.top, 12)
                                .padding(.trailing, 16)
                        }

                        LinearGradient(
                            colors: [Color.black.opacity(0.16), Color.black.opacity(0.74)],
                            startPoint: .top,
                            endPoint: .bottom
                        )

                        VStack {
                            HStack {
                                if !trip.dateRangeLabel.isEmpty {
                                    HStack(spacing: 5) {
                                        Image(systemName: "calendar")
                                            .font(.system(size: 11))
                                        Text(trip.dateRangeLabel)
                                            .font(.system(size: 11, weight: .medium))
                                    }
                                    .foregroundStyle(.white)
                                    .padding(.horizontal, 9)
                                    .padding(.vertical, 4)
                                    .background(Color.black.opacity(0.42))
                                    .clipShape(Capsule())
                                }
                                Spacer()
                                Text(entryLabel)
                                    .font(.system(size: 11, weight: .semibold))
                                    .foregroundStyle(.white)
                                    .padding(.horizontal, 10)
                                    .padding(.vertical, 4)
                                    .background(Color.black.opacity(0.42))
                                    .clipShape(Capsule())
                            }

                            Spacer()

                            HStack(alignment: .bottom) {
                                VStack(alignment: .leading, spacing: 2) {
                                    Text(trip.name)
                                        .font(.system(size: 18, weight: .bold))
                                        .foregroundStyle(.white)
                                        .lineLimit(1)
                                    let currencySubtitle = trip.isMultiCurrency
                                        ? trip.currenciesUsed.map(\.code).joined(separator: " · ")
                                        : currency.code
                                    Text("\(trip.members.count) \(trip.members.count == 1 ? "person" : "people") · \(currencySubtitle)")
                                        .font(.system(size: 12))
                                        .foregroundStyle(Color.white.opacity(0.85))
                                }
                                Spacer()
                                MemberAvatarStack(members: trip.members)
                            }
                        }
                        .padding(.horizontal, 14)
                        .padding(.vertical, 12)
                    }
                    .frame(height: 116)

                    HStack {
                        VStack(alignment: .leading, spacing: 2) {
                            let (label, value, color): (String, String, Color) = {
                                if trip.isMultiCurrency {
                                    let owedMap = trip.currentUserBalancesByCurrency.filter { $0.value > 0 }
                                    let oweMap = trip.currentUserBalancesByCurrency.filter { $0.value < 0 }.mapValues { -$0 }
                                    if isSolo {
                                        return ("Total spent", CurrencyConverter.formatMultiCurrencyAmounts(trip.totalSpentByCurrency, primaryCurrency: currency), c.ink)
                                    } else if !owedMap.isEmpty && oweMap.isEmpty {
                                        return ("You are owed", CurrencyConverter.formatMultiCurrencyAmounts(owedMap, primaryCurrency: currency), c.primary)
                                    } else if !oweMap.isEmpty && owedMap.isEmpty {
                                        return ("You owe", CurrencyConverter.formatMultiCurrencyAmounts(oweMap, primaryCurrency: currency), c.debt)
                                    } else if !owedMap.isEmpty && !oweMap.isEmpty {
                                        let pos = CurrencyConverter.formatMultiCurrencyAmounts(owedMap, primaryCurrency: currency)
                                        let neg = CurrencyConverter.formatMultiCurrencyAmounts(oweMap, primaryCurrency: currency)
                                        return ("Your balance", "+\(pos) · −\(neg)", c.ink)
                                    } else if trip.expenseCount == 0 {
                                        return ("Balance", "No expenses yet", c.muted)
                                    } else {
                                        return ("Your balance", "Settled up", c.primary)
                                    }
                                }
                                if isSolo {
                                    return ("Total spent", CurrencyFormatter.format(trip.totalSpentCents, currency: currency), c.ink)
                                } else if netCents > 0 {
                                    return ("You are owed", CurrencyFormatter.format(netCents, currency: currency), c.primary)
                                } else if netCents < 0 {
                                    return ("You owe", CurrencyFormatter.format(-netCents, currency: currency), c.debt)
                                } else if trip.expenseCount == 0 {
                                    return ("Balance", "No expenses yet", c.muted)
                                } else {
                                    return ("Your balance", "Settled up", c.primary)
                                }
                            }()
                            Text(label)
                                .font(.system(size: 12))
                                .foregroundStyle(c.muted)
                            Text(value)
                                .font(.system(size: (netCents == 0 && !isSolo && trip.expenseCount == 0) ? 15 : 17, weight: .heavy))
                                .foregroundStyle(color)
                        }

                        Spacer()

                        VStack(alignment: .trailing, spacing: 2) {
                            Text(isSolo ? "You paid" : "Trip total")
                                .font(.system(size: 12))
                                .foregroundStyle(c.muted)
                            Text(trip.isMultiCurrency
                                 ? CurrencyConverter.formatMultiCurrencyAmounts(isSolo ? trip.youPaidByCurrency : trip.totalSpentByCurrency, primaryCurrency: currency)
                                 : CurrencyFormatter.format(isSolo ? trip.youPaidCents : trip.totalSpentCents, currency: currency))
                                .font(.system(size: 14, weight: .bold))
                                .foregroundStyle(c.ink)
                        }
                    }
                    .padding(.horizontal, 16)
                    .padding(.vertical, 12)
                }
            }
            .buttonStyle(.plain)

            Divider().overlay(c.line)

            HStack(spacing: 0) {
                Button(action: onAddExpense) {
                    HStack(spacing: 6) {
                        Image(systemName: "plus")
                            .font(.system(size: 13, weight: .bold))
                        Text("Add expense")
                            .font(.system(size: 13, weight: .bold))
                    }
                    .foregroundStyle(c.primary)
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 12)
                }
                .buttonStyle(.plain)

                Rectangle()
                    .fill(c.line)
                    .frame(width: 1, height: 20)

                Button(action: onInviteLink) {
                    HStack(spacing: 6) {
                        Image(systemName: "square.and.arrow.up")
                            .font(.system(size: 12, weight: .semibold))
                        Text("Invite link")
                            .font(.system(size: 13, weight: .semibold))
                    }
                    .foregroundStyle(c.ink)
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 12)
                }
                .buttonStyle(.plain)
            }
        }
        .background(c.card)
        .clipShape(RoundedRectangle(cornerRadius: 22, style: .continuous))
        .overlay(
            RoundedRectangle(cornerRadius: 22, style: .continuous)
                .stroke(c.line, lineWidth: 1)
        )
    }
}

private struct MemberAvatarStack: View {
    @Environment(\.oxtopusColors) private var c
    let members: [Member]

    var body: some View {
        let visible = Array(members.prefix(4))
        let overflow = members.count - visible.count
        HStack(spacing: -7) {
            ForEach(visible) { member in
                MemberAvatar(
                    initials: member.initials,
                    colorTheme: member.avatarColorKey,
                    size: 24,
                    avatarPhotoPath: member.avatarPhotoPath
                )
                .overlay(Circle().stroke(Color.white.opacity(0.88), lineWidth: 1.5))
            }
            if overflow > 0 {
                Text("+\(overflow)")
                    .font(.system(size: 9, weight: .bold))
                    .foregroundStyle(.white)
                    .frame(width: 24, height: 24)
                    .background(Color.black.opacity(0.55))
                    .clipShape(Circle())
                    .overlay(Circle().stroke(Color.white.opacity(0.88), lineWidth: 1.5))
            }
        }
    }
}

private struct SettledTripCard: View {
    @Environment(\.oxtopusColors) private var c
    let trip: GroupSummary
    let onClick: () -> Void

    var body: some View {
        Button(action: onClick) {
            HStack(spacing: 12) {
                ZStack {
                    LinearGradient(
                        colors: [Color(hex: 0x102A1E), Color(hex: 0x1F5F3D)],
                        startPoint: .topLeading,
                        endPoint: .bottomTrailing
                    )
                    if let path = trip.customPhotoPath, !path.isEmpty, let uiImage = UIImage(contentsOfFile: path) {
                        Image(uiImage: uiImage)
                            .resizable()
                            .scaledToFill()
                    } else {
                        Image(systemName: "airplane")
                            .font(.system(size: 18))
                            .foregroundStyle(Color.white.opacity(0.9))
                    }
                }
                .frame(width: 46, height: 46)
                .clipShape(RoundedRectangle(cornerRadius: 13, style: .continuous))

                VStack(alignment: .leading, spacing: 2) {
                    Text(trip.name)
                        .font(.system(size: 15, weight: .bold))
                        .foregroundStyle(c.ink)
                        .lineLimit(1)
                    let datePart = trip.dateRangeLabel.isEmpty ? "" : " · \(trip.dateRangeLabel)"
                    Text("\(trip.members.count) \(trip.members.count == 1 ? "person" : "people")\(datePart) · \(CurrencyFormatter.format(trip.totalSpentCents, currency: trip.currency))")
                        .font(.system(size: 12))
                        .foregroundStyle(c.muted)
                        .lineLimit(1)
                }

                Spacer()

                SoftPillBadge(text: "Settled", containerColor: c.mint, contentColor: c.primary)
            }
            .padding(13)
            .background(c.card)
            .clipShape(RoundedRectangle(cornerRadius: 18, style: .continuous))
            .overlay(
                RoundedRectangle(cornerRadius: 18, style: .continuous)
                    .stroke(c.line, lineWidth: 1)
            )
        }
        .buttonStyle(.plain)
    }
}
