import OxtopusCore
import SwiftUI
import UIKit

struct TripDetailView: View {
    @Environment(\.oxtopusColors) private var c
    let detail: GroupDetailUiModel
    let onBack: () -> Void
    let onAddExpense: () -> Void
    let onShareTrip: () -> Void
    let onOpenTripSettings: () -> Void
    let onSettleTransfer: (SuggestedTransfer?) -> Void
    let onSettleMyPart: () -> Void
    let onSettleWholeTrip: () -> Void
    let onReopenTrip: () -> Void
    let onClickActivity: (ActivityItemUiModel) -> Void
    let onClickMember: (Member) -> Void
    var onFetchExchangeRates: () async -> ExchangeRateTable = { CurrencyConverter.fallbackRates }
    var onConvertTripToCurrency: (CurrencyOption, ExchangeRateTable) -> Void = { _, _ in }
    var highlightedExpenseId: Int64? = nil

    @State private var showSettlementsSheet = false
    @State private var showTotalsSheet = false
    @State private var showMembersSheet = false

    var body: some View {
        let trip = detail.summary
        let currency = trip.currency
        let userTransfers = detail.suggestedTransfers.filter { $0.involvesCurrentUser }

        ZStack(alignment: .bottomTrailing) {
            ScrollView {
                VStack(alignment: .leading, spacing: 0) {
                    // Hero cover header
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
                                .font(.system(size: 96))
                                .foregroundStyle(Color.white.opacity(0.14))
                                .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .trailing)
                                .padding(.trailing, 28)
                        }

                        LinearGradient(
                            colors: [Color.black.opacity(0.28), Color.clear, Color.black.opacity(0.78)],
                            startPoint: .top,
                            endPoint: .bottom
                        )

                        VStack(alignment: .leading) {
                            HStack {
                                Button(action: onBack) {
                                    Image(systemName: "chevron.left")
                                        .font(.system(size: 16, weight: .bold))
                                        .foregroundStyle(.white)
                                        .frame(width: 40, height: 40)
                                        .background(Color.black.opacity(0.48))
                                        .clipShape(Circle())
                                }
                                .buttonStyle(.plain)

                                Spacer()

                                Button(action: onOpenTripSettings) {
                                    Image(systemName: "gearshape.fill")
                                        .font(.system(size: 16, weight: .semibold))
                                        .foregroundStyle(.white)
                                        .frame(width: 40, height: 40)
                                        .background(Color.black.opacity(0.48))
                                        .clipShape(Circle())
                                }
                                .buttonStyle(.plain)
                            }
                            .padding(.top, 52)

                            Spacer()

                            Text(trip.name)
                                .font(.system(size: 28, weight: .bold))
                                .foregroundStyle(.white)
                                .lineLimit(2)

                            HStack(spacing: 8) {
                                if !trip.dateRangeLabel.isEmpty {
                                    heroChip(icon: "calendar", label: trip.dateRangeLabel)
                                }
                                Button {
                                    showMembersSheet = true
                                } label: {
                                    heroChip(
                                        icon: "person.2.fill",
                                        label: "\(trip.members.count) \(trip.members.count == 1 ? "person" : "people")"
                                    )
                                }
                                .buttonStyle(.plain)

                                if trip.isSettled {
                                    heroChip(icon: "checkmark", label: "Settled")
                                }
                            }
                        }
                        .padding(.horizontal, 18)
                        .padding(.bottom, 16)
                    }
                    .frame(height: 248)
                    .clipped()

                    // Balance headline
                    VStack(alignment: .leading, spacing: 6) {
                        if trip.isSettled {
                            Button { showSettlementsSheet = true } label: {
                                Text("This trip is settled")
                                    .font(.system(size: 18, weight: .semibold))
                                    .foregroundStyle(c.primary)
                            }
                            .buttonStyle(.plain)
                            if trip.totalSpentCents > 0 {
                                Text("Total trip spend \(CurrencyFormatter.format(trip.totalSpentCents, currency: currency)) · All payments sorted out")
                                    .font(.system(size: 13))
                                    .foregroundStyle(c.muted)
                            }
                        } else if trip.members.count <= 1 {
                            if trip.totalSpentCents > 0 {
                                (Text("Total trip spend ").foregroundColor(c.ink)
                                    + Text(CurrencyFormatter.format(trip.totalSpentCents, currency: currency)).foregroundColor(c.primary).bold())
                                    .font(.system(size: 18, weight: .semibold))
                                Text("Only you in this trip so far · Invite friends to split expenses")
                                    .font(.system(size: 13))
                                    .foregroundStyle(c.muted)
                            } else {
                                Text("Invite friends or add your first expense")
                                    .font(.system(size: 16, weight: .medium))
                                    .foregroundStyle(c.muted)
                            }
                        } else if userTransfers.count == 1, let t = userTransfers.first {
                            Button { onSettleTransfer(t) } label: {
                                if t.currentUserIsPayer {
                                    (Text("You owe \(TripDateFormatter.shortMemberName(t.toMemberName)) ").foregroundColor(c.ink)
                                        + Text(CurrencyFormatter.format(t.amountCents, currency: t.currency)).foregroundColor(c.debt).bold())
                                        .font(.system(size: 18, weight: .semibold))
                                } else {
                                    (Text("\(TripDateFormatter.shortMemberName(t.fromMemberName)) owes you ").foregroundColor(c.ink)
                                        + Text(CurrencyFormatter.format(t.amountCents, currency: t.currency)).foregroundColor(c.primary).bold())
                                        .font(.system(size: 18, weight: .semibold))
                                }
                            }
                            .buttonStyle(.plain)
                        } else if userTransfers.count > 1 {
                            if trip.isMultiCurrency {
                                let owedMap = trip.currentUserBalancesByCurrency.filter { $0.value > 0 }
                                let oweMap = trip.currentUserBalancesByCurrency.filter { $0.value < 0 }.mapValues { -$0 }
                                Group {
                                    if !owedMap.isEmpty && oweMap.isEmpty {
                                        (Text("Overall, you are owed ").foregroundColor(c.ink)
                                            + Text(CurrencyConverter.formatMultiCurrencyAmounts(owedMap, primaryCurrency: currency)).foregroundColor(c.primary).bold())
                                    } else if !oweMap.isEmpty && owedMap.isEmpty {
                                        (Text("Overall, you owe ").foregroundColor(c.ink)
                                            + Text(CurrencyConverter.formatMultiCurrencyAmounts(oweMap, primaryCurrency: currency)).foregroundColor(c.debt).bold())
                                    } else if !owedMap.isEmpty && !oweMap.isEmpty {
                                        (Text("Overall: ").foregroundColor(c.ink)
                                            + Text("+\(CurrencyConverter.formatMultiCurrencyAmounts(owedMap, primaryCurrency: currency))").foregroundColor(c.primary).bold()
                                            + Text(" · ").foregroundColor(c.muted)
                                            + Text("−\(CurrencyConverter.formatMultiCurrencyAmounts(oweMap, primaryCurrency: currency))").foregroundColor(c.debt).bold())
                                    } else {
                                        Text("Your trip balances offset").foregroundColor(c.ink)
                                    }
                                }
                                .font(.system(size: 18, weight: .semibold))
                            } else {
                                let netCents = trip.owedToYouCents - trip.youOweCents
                                Group {
                                    if netCents > 0 {
                                        (Text("Overall, you are owed ").foregroundColor(c.ink)
                                            + Text(CurrencyFormatter.format(netCents, currency: currency)).foregroundColor(c.primary).bold())
                                    } else if netCents < 0 {
                                        (Text("Overall, you owe ").foregroundColor(c.ink)
                                            + Text(CurrencyFormatter.format(-netCents, currency: currency)).foregroundColor(c.debt).bold())
                                    } else {
                                        Text("Your trip balances offset").foregroundColor(c.ink)
                                    }
                                }
                                .font(.system(size: 18, weight: .semibold))
                            }

                            ForEach(Array(userTransfers.prefix(4))) { transfer in
                                Button { onSettleTransfer(transfer) } label: {
                                    if transfer.currentUserIsPayer {
                                        (Text("You owe \(TripDateFormatter.shortMemberName(transfer.toMemberName)) ").foregroundColor(c.muted)
                                            + Text(CurrencyFormatter.format(transfer.amountCents, currency: transfer.currency)).foregroundColor(c.debt).fontWeight(.semibold))
                                            .font(.system(size: 13))
                                    } else {
                                        (Text("\(TripDateFormatter.shortMemberName(transfer.fromMemberName)) owes you ").foregroundColor(c.muted)
                                            + Text(CurrencyFormatter.format(transfer.amountCents, currency: transfer.currency)).foregroundColor(c.primary).fontWeight(.semibold))
                                            .font(.system(size: 13))
                                    }
                                }
                                .buttonStyle(.plain)
                            }
                        } else if !detail.suggestedTransfers.isEmpty, let firstOther = detail.suggestedTransfers.first {
                            Text("You are settled up")
                                .font(.system(size: 17, weight: .semibold))
                                .foregroundStyle(c.primary)
                            Button { showSettlementsSheet = true } label: {
                                Text("\(TripDateFormatter.shortMemberName(firstOther.fromMemberName)) owes \(TripDateFormatter.shortMemberName(firstOther.toMemberName)) \(CurrencyFormatter.format(firstOther.amountCents, currency: firstOther.currency))")
                                    .font(.system(size: 13))
                                    .foregroundStyle(c.muted)
                            }
                            .buttonStyle(.plain)
                        } else if trip.expenseCount == 0 {
                            Text("No expenses yet")
                                .font(.system(size: 16, weight: .medium))
                                .foregroundStyle(c.muted)
                        } else {
                            Text("You are all settled up")
                                .font(.system(size: 17, weight: .semibold))
                                .foregroundStyle(c.primary)
                        }
                    }
                    .padding(.horizontal, 18)
                    .padding(.vertical, 14)

                    // Action pill bar
                    ScrollView(.horizontal, showsIndicators: false) {
                        HStack(spacing: 8) {
                            actionPill(title: "Invite friends", filled: false, action: onShareTrip)
                            actionPill(title: "Totals", filled: false) {
                                showTotalsSheet = true
                            }
                            actionPill(title: "People (\(trip.members.count))", filled: false) {
                                showMembersSheet = true
                            }
                        }
                        .padding(.horizontal, 18)
                        .padding(.vertical, 4)
                    }

                    // Activities list
                    VStack(spacing: 0) {
                        if detail.activities.isEmpty {
                            CardListContainer {
                                VStack(alignment: .leading, spacing: 6) {
                                    Text("No expenses yet")
                                        .font(.system(size: 17, weight: .bold))
                                        .foregroundStyle(c.ink)
                                    Text("Tap Add expense below to record the first shared expense in this trip.")
                                        .font(.system(size: 14))
                                        .foregroundStyle(c.muted)
                                }
                                .padding(20)
                                .frame(maxWidth: .infinity, alignment: .leading)
                            }
                            .padding(.horizontal, 18)
                            .padding(.top, 14)
                        } else {
                            LazyVStack(spacing: 0) {
                                ForEach(detail.activities) { item in
                                    expenseRow(
                                        item: item,
                                        currency: item.currency,
                                        identityMemberId: trip.identityMemberId,
                                        isHighlighted: item.id == highlightedExpenseId
                                    )
                                }
                            }
                            .padding(.top, 8)
                        }

                        if !detail.activities.isEmpty || trip.isSettled {
                            let isSoloTrip = trip.members.count <= 1
                            settleTripFooterButton(isSettled: trip.isSettled, isSoloTrip: isSoloTrip) {
                                showSettlementsSheet = true
                            }
                            .padding(.horizontal, 18)
                            .padding(.top, 16)
                            if isSoloTrip && !trip.isSettled {
                                Text("Invite friends to settle balances, or tap above to mark this trip as settled")
                                    .font(.system(size: 12))
                                    .foregroundStyle(c.muted)
                                    .multilineTextAlignment(.center)
                                    .frame(maxWidth: .infinity)
                                    .padding(.horizontal, 24)
                                    .padding(.top, 6)
                            }
                        }
                    }
                    .padding(.bottom, 96)
                }
            }
            .ignoresSafeArea(edges: .top)
            .background(c.bg.ignoresSafeArea())

            Button(action: onAddExpense) {
                HStack(spacing: 8) {
                    Image(systemName: "doc.text.fill")
                        .font(.system(size: 15, weight: .bold))
                    Text("Add expense")
                        .font(.system(size: 15, weight: .bold))
                }
                .foregroundStyle(c.onPrimary)
                .padding(.horizontal, 18)
                .padding(.vertical, 14)
                .background(c.primary)
                .clipShape(Capsule())
                .shadow(color: Color.black.opacity(0.18), radius: 8, y: 4)
            }
            .buttonStyle(.plain)
            .padding(.trailing, 20)
            .padding(.bottom, 18)
        }
        .sheet(isPresented: $showSettlementsSheet) {
            TripSettlementsSheet(
                detail: detail,
                onDismiss: { showSettlementsSheet = false },
                onSettleTransfer: { transfer in
                    showSettlementsSheet = false
                    onSettleTransfer(transfer)
                },
                onSettleMyPart: {
                    showSettlementsSheet = false
                    onSettleMyPart()
                },
                onSettleWholeTrip: {
                    showSettlementsSheet = false
                    onSettleWholeTrip()
                },
                onReopenTrip: {
                    showSettlementsSheet = false
                    onReopenTrip()
                },
                onClickSettlementActivity: { item in
                    showSettlementsSheet = false
                    onClickActivity(item)
                },
                onFetchExchangeRates: onFetchExchangeRates,
                onConvertTripToCurrency: onConvertTripToCurrency
            )
        }
        .sheet(isPresented: $showTotalsSheet) {
            TripTotalsSheet(detail: detail) { showTotalsSheet = false }
        }
        .sheet(isPresented: $showMembersSheet) {
            TripMembersSheet(
                detail: detail,
                onDismiss: { showMembersSheet = false },
                onInvite: {
                    showMembersSheet = false
                    onShareTrip()
                },
                onClickMember: { member in
                    showMembersSheet = false
                    onClickMember(member)
                }
            )
        }
    }

    private func heroChip(icon: String, label: String) -> some View {
        HStack(spacing: 6) {
            Image(systemName: icon)
                .font(.system(size: 12))
            Text(label)
                .font(.system(size: 12, weight: .medium))
        }
        .foregroundStyle(.white)
        .padding(.horizontal, 11)
        .padding(.vertical, 6)
        .background(Color.black.opacity(0.48))
        .clipShape(Capsule())
    }

    private func actionPill(title: String, filled: Bool, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Text(title)
                .font(.system(size: 13, weight: .semibold))
                .foregroundStyle(filled ? c.onPrimary : c.ink)
                .padding(.horizontal, 16)
                .padding(.vertical, 9)
                .background(filled ? c.primary : c.card)
                .clipShape(Capsule())
                .overlay(Capsule().stroke(filled ? Color.clear : c.line, lineWidth: 1))
        }
        .buttonStyle(.plain)
    }

    private func settleTripFooterButton(isSettled: Bool, isSoloTrip: Bool = false, action: @escaping () -> Void) -> some View {
        let mutedAppearance = isSettled || isSoloTrip
        return Button(action: action) {
            HStack(spacing: 8) {
                Image(systemName: isSettled ? "checkmark" : "arrow.left.arrow.right")
                    .font(.system(size: 14, weight: .bold))
                Text(isSettled ? "View settlements" : "Settle up")
                    .font(.system(size: 14, weight: mutedAppearance ? .semibold : .bold))
            }
            .frame(maxWidth: .infinity)
            .frame(height: 48)
            .foregroundStyle(mutedAppearance ? c.muted : c.primary)
            .background(mutedAppearance ? c.card : c.mint)
            .clipShape(RoundedRectangle(cornerRadius: 15, style: .continuous))
            .overlay(
                RoundedRectangle(cornerRadius: 15, style: .continuous)
                    .stroke(mutedAppearance ? c.line : c.mintBorder, lineWidth: 1)
            )
        }
        .buttonStyle(.plain)
    }

    private func expenseRow(
        item: ActivityItemUiModel,
        currency: CurrencyOption,
        identityMemberId: Int64,
        isHighlighted: Bool = false
    ) -> some View {
        let md = TripDateFormatter.formatMonthAndDay(epochMs: item.createdAtEpochMs)
        return Button {
            onClickActivity(item)
        } label: {
            HStack(spacing: 12) {
                VStack(spacing: 1) {
                    Text(md.month)
                        .font(.system(size: 11))
                        .foregroundStyle(c.muted)
                    Text(md.day)
                        .font(.system(size: 17, weight: .semibold))
                        .foregroundStyle(c.muted)
                }
                .frame(width: 34)

                CategoryTile(
                    iconKey: item.isSettlement ? .check : item.categoryIcon,
                    colorTheme: .mint,
                    size: 44,
                    cornerRadius: 10,
                    iconSize: 18,
                    customPhotoPath: item.isSettlement ? nil : item.receiptPhotoPath
                )

                VStack(alignment: .leading, spacing: 2) {
                    Text(item.description)
                        .font(.system(size: 15, weight: .medium))
                        .foregroundStyle(c.ink)
                        .lineLimit(1)
                    let subtitle: String = {
                        if item.isSettlement { return item.paidByLabel }
                        let payer = item.paidByMemberId == identityMemberId ? "You" : TripDateFormatter.shortMemberName(item.paidByName)
                        let receipt = (item.receiptPhotoPath ?? "").isEmpty ? "" : " · Receipt"
                        return "\(payer) paid \(CurrencyFormatter.format(item.totalAmountCents, currency: currency))\(receipt)"
                    }()
                    Text(subtitle)
                        .font(.system(size: 13))
                        .foregroundStyle(c.muted)
                        .lineLimit(1)
                }

                Spacer()

                VStack(alignment: .trailing, spacing: 2) {
                    if item.isSettlement {
                        Text("settled").font(.system(size: 11)).foregroundStyle(c.primary)
                        Text(CurrencyFormatter.format(item.totalAmountCents, currency: currency))
                            .font(.system(size: 14, weight: .semibold))
                            .foregroundStyle(c.primary)
                    } else if item.currentUserDeltaCents > 0 {
                        Text("you lent").font(.system(size: 11)).foregroundStyle(c.primary)
                        Text(CurrencyFormatter.format(item.currentUserDeltaCents, currency: currency))
                            .font(.system(size: 14, weight: .semibold))
                            .foregroundStyle(c.primary)
                    } else if item.currentUserDeltaCents < 0 {
                        Text("you borrowed").font(.system(size: 11)).foregroundStyle(c.debt)
                        Text(CurrencyFormatter.format(-item.currentUserDeltaCents, currency: currency))
                            .font(.system(size: 14, weight: .semibold))
                            .foregroundStyle(c.debt)
                    } else if item.paidByMemberId == identityMemberId {
                        Text("you paid").font(.system(size: 11)).foregroundStyle(c.muted)
                        Text(CurrencyFormatter.format(item.totalAmountCents, currency: currency))
                            .font(.system(size: 14, weight: .semibold))
                            .foregroundStyle(c.muted)
                    } else {
                        Text("not involved").font(.system(size: 11)).foregroundStyle(c.muted)
                    }
                }
            }
            .padding(.horizontal, 18)
            .padding(.vertical, 12)
            .background(isHighlighted ? c.mint.opacity(0.65) : Color.clear)
            .animation(.easeInOut(duration: 0.5), value: isHighlighted)
        }
        .buttonStyle(.plain)
    }
}

private struct TripTotalsSheet: View {
    @Environment(\.oxtopusColors) private var c
    let detail: GroupDetailUiModel
    let onDismiss: () -> Void

    var body: some View {
        let trip = detail.summary
        let currency = trip.currency
        let nonSettlement = detail.activities.filter { !$0.isSettlement }
        let yourShareByCurrency: [CurrencyOption: Int64] = {
            var map: [CurrencyOption: Int64] = [:]
            for activity in nonSettlement {
                let share = activity.shares
                    .filter { $0.member.id == trip.identityMemberId }
                    .reduce(Int64(0)) { $0 + $1.owedAmountCents }
                if share > 0 {
                    map[activity.currency, default: 0] += share
                }
            }
            return map
        }()
        let yourShareCents = yourShareByCurrency[currency] ?? 0

        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 14) {
                    CardListContainer(cornerRadius: 16) {
                        VStack(spacing: 10) {
                            totalRow(
                                "Total trip spend",
                                trip.isMultiCurrency ? CurrencyConverter.formatMultiCurrencyAmounts(trip.totalSpentByCurrency, primaryCurrency: currency) : CurrencyFormatter.format(trip.totalSpentCents, currency: currency),
                                c.ink
                            )
                            Divider().overlay(c.line)
                            totalRow(
                                "Total you paid for",
                                trip.isMultiCurrency ? CurrencyConverter.formatMultiCurrencyAmounts(trip.youPaidByCurrency, primaryCurrency: currency) : CurrencyFormatter.format(trip.youPaidCents, currency: currency),
                                c.primary
                            )
                            Divider().overlay(c.line)
                            totalRow(
                                "Your total share",
                                trip.isMultiCurrency ? CurrencyConverter.formatMultiCurrencyAmounts(yourShareByCurrency, primaryCurrency: currency) : CurrencyFormatter.format(yourShareCents, currency: currency),
                                c.ink
                            )
                        }
                        .padding(14)
                    }

                    if trip.members.count > 1 {
                        Text("Member balances")
                            .font(.system(size: 13, weight: .semibold))
                            .foregroundStyle(c.muted)
                        CardListContainer(cornerRadius: 16) {
                            ForEach(Array(trip.members.enumerated()), id: \.element.id) { idx, member in
                                if idx > 0 { Divider().overlay(c.line) }
                                let bal = detail.memberBalances[member.id] ?? 0
                                let name = member.id == trip.identityMemberId
                                    ? ProfileHelper.formatCurrentUserLabel(member.firstName)
                                    : member.name
                                let memberBalancesMap = detail.memberBalancesByCurrency
                                    .mapValues { $0[member.id] ?? 0 }
                                    .filter { $0.value != 0 }
                                let balText: String = {
                                    if trip.isMultiCurrency {
                                        if memberBalancesMap.isEmpty { return "Settled" }
                                        return memberBalancesMap
                                            .sorted { lhs, rhs in
                                                if lhs.key == currency && rhs.key != currency { return true }
                                                if rhs.key == currency && lhs.key != currency { return false }
                                                return lhs.key.code < rhs.key.code
                                            }
                                            .map { CurrencyFormatter.formatSigned($0.value, currency: $0.key) }
                                            .joined(separator: " · ")
                                    } else {
                                        return bal == 0 ? "Settled" : CurrencyFormatter.formatSigned(bal, currency: currency)
                                    }
                                }()
                                HStack {
                                    Text(name)
                                        .font(.system(size: 14, weight: .medium))
                                        .foregroundStyle(c.ink)
                                    Spacer()
                                    Text(balText)
                                        .font(.system(size: 14, weight: .bold))
                                        .foregroundStyle(bal > 0 ? c.primary : (bal < 0 ? c.debt : c.muted))
                                }
                                .padding(.horizontal, 14)
                                .padding(.vertical, 10)
                            }
                        }
                    }

                    OxtopusButton(title: "Close", action: onDismiss)
                }
                .padding(20)
            }
            .background(c.card.ignoresSafeArea())
            .navigationTitle("Trip totals")
            .navigationBarTitleDisplayMode(.inline)
        }
        .presentationDetents([.medium, .large])
        .presentationDragIndicator(.visible)
        .presentationBackground(c.card)
    }

    private func totalRow(_ label: String, _ value: String, _ color: Color) -> some View {
        HStack {
            Text(label).font(.system(size: 14)).foregroundStyle(c.muted)
            Spacer()
            Text(value).font(.system(size: 15, weight: .bold)).foregroundStyle(color)
        }
    }
}

private struct TripMembersSheet: View {
    @Environment(\.oxtopusColors) private var c
    let detail: GroupDetailUiModel
    let onDismiss: () -> Void
    let onInvite: () -> Void
    let onClickMember: (Member) -> Void

    var body: some View {
        let trip = detail.summary
        let currency = trip.currency

        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 12) {
                    Text("Tap a person to view their profile or settle.")
                        .font(.system(size: 13))
                        .foregroundStyle(c.muted)

                    CardListContainer(cornerRadius: 16) {
                        ForEach(Array(trip.members.enumerated()), id: \.element.id) { idx, member in
                            if idx > 0 { Divider().overlay(c.line) }
                            let bal = detail.memberBalances[member.id] ?? 0
                            let isSelf = member.id == trip.identityMemberId
                            let label = isSelf
                                ? ProfileHelper.formatCurrentUserLabel(member.firstName)
                                : member.name
                            Button {
                                onClickMember(member)
                            } label: {
                                HStack(spacing: 10) {
                                    MemberAvatar(
                                        initials: member.initials,
                                        colorTheme: member.avatarColorKey,
                                        size: 34,
                                        avatarPhotoPath: member.avatarPhotoPath
                                    )
                                    Text(label)
                                        .font(.system(size: 14, weight: .semibold))
                                        .foregroundStyle(c.ink)
                                    Spacer()
                                    let memberBalancesMap = detail.memberBalancesByCurrency
                                        .mapValues { $0[member.id] ?? 0 }
                                        .filter { $0.value != 0 }
                                    let balText: String = {
                                        if trip.isMultiCurrency {
                                            if memberBalancesMap.isEmpty { return "Settled" }
                                            return memberBalancesMap
                                                .sorted { lhs, rhs in
                                                    if lhs.key == currency && rhs.key != currency { return true }
                                                    if rhs.key == currency && lhs.key != currency { return false }
                                                    return lhs.key.code < rhs.key.code
                                                }
                                                .map { CurrencyFormatter.formatSigned($0.value, currency: $0.key) }
                                                .joined(separator: " · ")
                                        } else {
                                            return bal == 0 ? "Settled" : CurrencyFormatter.formatSigned(bal, currency: currency)
                                        }
                                    }()
                                    Text(balText)
                                        .font(.system(size: 13, weight: .bold))
                                        .foregroundStyle(bal > 0 ? c.primary : (bal < 0 ? c.debt : c.muted))
                                }
                                .padding(.horizontal, 14)
                                .padding(.vertical, 11)
                            }
                            .buttonStyle(.plain)
                        }
                    }

                    HStack(spacing: 10) {
                        OxtopusButton(title: "Invite", iconSystemName: "square.and.arrow.up", isSecondary: true, action: onInvite)
                        OxtopusButton(title: "Close", action: onDismiss)
                    }
                }
                .padding(20)
            }
            .background(c.card.ignoresSafeArea())
            .navigationTitle("People in \(trip.name)")
            .navigationBarTitleDisplayMode(.inline)
        }
        .presentationDetents([.medium, .large])
        .presentationDragIndicator(.visible)
        .presentationBackground(c.card)
    }
}

private struct TripSettlementsSheet: View {
    @Environment(\.oxtopusColors) private var c
    let detail: GroupDetailUiModel
    let onDismiss: () -> Void
    let onSettleTransfer: (SuggestedTransfer?) -> Void
    let onSettleMyPart: () -> Void
    let onSettleWholeTrip: () -> Void
    let onReopenTrip: () -> Void
    let onClickSettlementActivity: (ActivityItemUiModel) -> Void
    var onFetchExchangeRates: () async -> ExchangeRateTable = { CurrencyConverter.fallbackRates }
    var onConvertTripToCurrency: (CurrencyOption, ExchangeRateTable) -> Void = { _, _ in }

    @State private var showSettleMyPartConfirm = false
    @State private var showSettleWholeTripConfirm = false
    @State private var isFetchingFx = false
    @State private var pendingConvertRates: ExchangeRateTable?

    var body: some View {
        let trip = detail.summary
        let currency = trip.currency
        let foreignCurrencies = trip.currenciesUsed.filter { $0 != currency }
        let myTransfers = detail.suggestedTransfers.filter { $0.involvesCurrentUser }
        let otherOpenTransfers = detail.suggestedTransfers.filter { !$0.involvesCurrentUser }
        let canSettleMyPart = !trip.isSettled && !myTransfers.isEmpty
        let canReopen = trip.isSettled && trip.isManuallySettled && (trip.members.count <= 1 || trip.expenseCount == 0)
        let recordedSettlements = detail.activities.filter { $0.isSettlement }
        let membersById = Dictionary(uniqueKeysWithValues: trip.members.map { ($0.id, $0) })
        let settleStatusSubtitle = trip.isSettled
            ? "All balances in \(trip.name) are settled"
            : (trip.simplifyDebts ? "Simplified debts · Fewest payments needed" : "Direct pairwise balances")

        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 14) {
                    Text(settleStatusSubtitle)
                        .font(.system(size: 13))
                        .foregroundStyle(c.muted)

                    if trip.isSettled {
                        VStack(alignment: .leading, spacing: 8) {
                            CategoryTile(iconKey: .check, colorTheme: .mint, size: 40, cornerRadius: 12, iconSize: 18)
                            Text("Trip settled")
                                .font(.system(size: 16, weight: .bold))
                                .foregroundStyle(c.ink)
                            Text("All payments in \(trip.name) have been sorted out outside Oxtopus.")
                                .font(.system(size: 13))
                                .foregroundStyle(c.muted)
                        }
                        .padding(16)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .background(c.bg)
                        .clipShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
                    } else {
                        VStack(alignment: .leading, spacing: 8) {
                            Text("Settle your part")
                                .font(.system(size: 15, weight: .bold))
                                .foregroundStyle(c.ink)
                            Text(canSettleMyPart
                                ? "\(myTransfers.count) open \(myTransfers.count == 1 ? "payment" : "payments") involving you · Records settlement entries so your balance becomes zero."
                                : "Your balance is already \(CurrencyFormatter.format(0, currency: currency)). Nothing left for you to pay or collect.")
                                .font(.system(size: 13))
                                .foregroundStyle(c.muted)
                            OxtopusButton(
                                title: canSettleMyPart ? "Settle my part" : "Your part is settled",
                                isSecondary: !canSettleMyPart,
                                isEnabled: canSettleMyPart
                            ) {
                                showSettleMyPartConfirm = true
                            }
                        }
                        .padding(14)
                        .background(c.bg)
                        .clipShape(RoundedRectangle(cornerRadius: 16, style: .continuous))

                        if !foreignCurrencies.isEmpty {
                            VStack(alignment: .leading, spacing: 8) {
                                Text("Convert all to \(currency.code)")
                                    .font(.system(size: 15, weight: .bold))
                                    .foregroundStyle(c.ink)
                                Text("Combine \(foreignCurrencies.map(\.code).joined(separator: ", ")) expenses into \(currency.code) using live ECB exchange rates for one unified settlement.")
                                    .font(.system(size: 13))
                                    .foregroundStyle(c.muted)
                                OxtopusButton(
                                    title: isFetchingFx ? "Fetching ECB rates…" : "Convert all to \(currency.code)",
                                    isEnabled: !isFetchingFx
                                ) {
                                    isFetchingFx = true
                                    Task {
                                        let rates = await onFetchExchangeRates()
                                        isFetchingFx = false
                                        pendingConvertRates = rates
                                    }
                                }
                            }
                            .padding(14)
                            .background(c.mint)
                            .clipShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
                            .overlay(RoundedRectangle(cornerRadius: 16, style: .continuous).stroke(c.mintBorder, lineWidth: 1))
                        }

                        VStack(alignment: .leading, spacing: 8) {
                            Text("Settle whole trip")
                                .font(.system(size: 15, weight: .bold))
                                .foregroundStyle(c.ink)
                            Text(detail.suggestedTransfers.isEmpty
                                ? "Marks this trip as settled once all payments have been sorted out outside this app."
                                : "Marks all \(detail.suggestedTransfers.count) remaining \(detail.suggestedTransfers.count == 1 ? "payment" : "payments") as sorted out outside this app and settles the trip.")
                                .font(.system(size: 13))
                                .foregroundStyle(c.muted)
                            OxtopusButton(title: "Settle whole trip", isSecondary: canSettleMyPart) {
                                showSettleWholeTripConfirm = true
                            }
                        }
                        .padding(14)
                        .background(c.bg)
                        .clipShape(RoundedRectangle(cornerRadius: 16, style: .continuous))

                        if !detail.suggestedTransfers.isEmpty {
                            Text("Open payments (\(detail.suggestedTransfers.count))")
                                .font(.system(size: 13, weight: .semibold))
                                .foregroundStyle(c.muted)
                            CardListContainer(cornerRadius: 16) {
                                ForEach(Array(detail.suggestedTransfers.enumerated()), id: \.element.id) { idx, transfer in
                                    if idx > 0 { Divider().overlay(c.line) }
                                    let counterpartyId = transfer.fromMemberId == trip.identityMemberId ? transfer.toMemberId : transfer.fromMemberId
                                    let counterparty = membersById[counterpartyId]
                                    Button {
                                        onSettleTransfer(transfer)
                                    } label: {
                                        HStack(spacing: 10) {
                                            if let counterparty {
                                                MemberAvatar(
                                                    initials: counterparty.initials,
                                                    colorTheme: counterparty.avatarColorKey,
                                                    size: 36,
                                                    avatarPhotoPath: counterparty.avatarPhotoPath
                                                )
                                            } else {
                                                CategoryTile(
                                                    iconKey: .transfer,
                                                    colorTheme: trip.colorTheme,
                                                    size: 36,
                                                    cornerRadius: 11,
                                                    iconSize: 17
                                                )
                                            }
                                            VStack(alignment: .leading, spacing: 2) {
                                                Text(transferHeadline(transfer, identityMemberId: trip.identityMemberId))
                                                    .font(.system(size: 14, weight: .semibold))
                                                    .foregroundStyle(c.ink)
                                                Text(CurrencyFormatter.format(transfer.amountCents, currency: transfer.currency))
                                                    .font(.system(size: 14, weight: .bold))
                                                    .foregroundStyle(transfer.currentUserIsPayer ? c.debt : (transfer.involvesCurrentUser ? c.primary : c.ink))
                                            }
                                            Spacer()
                                            SoftPillBadge(text: "Settle", containerColor: c.mint, contentColor: c.primary)
                                        }
                                        .padding(.horizontal, 14)
                                        .padding(.vertical, 12)
                                    }
                                    .buttonStyle(.plain)
                                }
                            }
                        }
                    }

                    if !recordedSettlements.isEmpty {
                        Text("Recorded settlements (\(recordedSettlements.count))")
                            .font(.system(size: 13, weight: .semibold))
                            .foregroundStyle(c.muted)
                        CardListContainer(cornerRadius: 16) {
                            ForEach(Array(recordedSettlements.enumerated()), id: \.element.id) { idx, item in
                                if idx > 0 { Divider().overlay(c.line) }
                                let md = TripDateFormatter.formatMonthAndDay(epochMs: item.createdAtEpochMs)
                                Button {
                                    onClickSettlementActivity(item)
                                } label: {
                                    HStack(spacing: 10) {
                                        CategoryTile(iconKey: .check, colorTheme: .mint, size: 34, cornerRadius: 10, iconSize: 16)
                                        VStack(alignment: .leading, spacing: 2) {
                                            Text(item.paidByLabel)
                                                .font(.system(size: 14, weight: .medium))
                                                .foregroundStyle(c.ink)
                                            Text("\(md.month) \(md.day)")
                                                .font(.system(size: 12))
                                                .foregroundStyle(c.muted)
                                        }
                                        Spacer()
                                        Text(CurrencyFormatter.format(item.totalAmountCents, currency: item.currency))
                                            .font(.system(size: 14, weight: .bold))
                                            .foregroundStyle(c.primary)
                                    }
                                    .padding(.horizontal, 14)
                                    .padding(.vertical, 11)
                                }
                                .buttonStyle(.plain)
                            }
                        }
                    }

                    HStack(spacing: 10) {
                        if canReopen {
                            OxtopusButton(title: "Reopen trip", isSecondary: true, action: onReopenTrip)
                        } else if trip.members.count > 1 {
                            OxtopusButton(title: "Custom payment", isSecondary: true) {
                                onSettleTransfer(nil)
                            }
                        }
                        OxtopusButton(title: "Close", action: onDismiss)
                    }
                }
                .padding(20)
            }
            .background(c.card.ignoresSafeArea())
            .navigationTitle("Settle up")
            .navigationBarTitleDisplayMode(.inline)
            .alert("Settle your part?", isPresented: $showSettleMyPartConfirm) {
                Button("Confirm", action: onSettleMyPart)
                Button("Cancel", role: .cancel) {}
            } message: {
                let lines = myTransfers.map {
                    "• \(transferHeadline($0, identityMemberId: trip.identityMemberId)): \(CurrencyFormatter.format($0.amountCents, currency: $0.currency))"
                }.joined(separator: "\n")
                let extra = otherOpenTransfers.isEmpty ? "" : "\n\nOther members still have open balances in this trip."
                Text("This will record settlement entries outside Oxtopus so your balance in \(trip.name) becomes zero:\n\n\(lines)\(extra)")
            }
            .alert("Settle whole trip?", isPresented: $showSettleWholeTripConfirm) {
                Button("Confirm", action: onSettleWholeTrip)
                Button("Cancel", role: .cancel) {}
            } message: {
                if detail.suggestedTransfers.isEmpty {
                    Text("This will mark all remaining balances in \(trip.name) as settled outside Oxtopus.")
                } else {
                    let lines = detail.suggestedTransfers.map {
                        "• \(transferHeadline($0, identityMemberId: trip.identityMemberId)): \(CurrencyFormatter.format($0.amountCents, currency: $0.currency))"
                    }.joined(separator: "\n")
                    Text("This will mark all remaining balances in \(trip.name) as settled outside Oxtopus:\n\n\(lines)")
                }
            }
            .alert(
                "Convert all to \(currency.code)?",
                isPresented: Binding(
                    get: { pendingConvertRates != nil },
                    set: { if !$0 { pendingConvertRates = nil } }
                ),
                presenting: pendingConvertRates
            ) { rates in
                Button("Convert all") {
                    pendingConvertRates = nil
                    onConvertTripToCurrency(currency, rates)
                    onDismiss()
                }
                Button("Cancel", role: .cancel) {
                    pendingConvertRates = nil
                }
            } message: { rates in
                let foreignCount = detail.activities.filter { $0.currency != currency }.count
                let rateLines = foreignCurrencies.map { fromCur in
                    "• \(CurrencyConverter.formatRate(from: fromCur, to: currency, table: rates))"
                }.joined(separator: "\n")
                let sourceLabel = rates.isFallback ? rates.date : "ECB rates · \(rates.date)"
                Text("\(foreignCount) \(foreignCount == 1 ? "entry" : "entries") will be converted to \(currency.code) (\(sourceLabel)):\n\n\(rateLines)")
            }
        }
        .presentationDragIndicator(.visible)
        .presentationBackground(c.card)
    }

    private func transferHeadline(_ transfer: SuggestedTransfer, identityMemberId: Int64) -> String {
        if transfer.fromMemberId == identityMemberId {
            return "You owe \(TripDateFormatter.shortMemberName(transfer.toMemberName))"
        } else if transfer.toMemberId == identityMemberId {
            return "\(TripDateFormatter.shortMemberName(transfer.fromMemberName)) owes you"
        } else {
            return "\(TripDateFormatter.shortMemberName(transfer.fromMemberName)) owes \(TripDateFormatter.shortMemberName(transfer.toMemberName))"
        }
    }
}
