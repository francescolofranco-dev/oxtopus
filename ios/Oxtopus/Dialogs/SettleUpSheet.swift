import OxtopusCore
import SwiftUI

struct SettleUpSheet: View {
    @Environment(\.oxtopusColors) private var c
    let groupDetails: [GroupDetailUiModel]
    let initialGroupId: Int64?
    let initialTransfer: SuggestedTransfer?
    var onInviteFriends: ((Int64) -> Void)? = nil
    let onDismiss: () -> Void
    let onConfirmSettlement: (Int64, Int64, Int64, Int64, String, CurrencyOption) -> Void

    @State private var selectedGroupId: Int64
    @State private var selectedCurrency: CurrencyOption
    @State private var payerId: Int64
    @State private var receiverId: Int64
    @State private var amountText: String
    @State private var notes = ""
    @State private var errorMessage: String?
    @State private var isMemberError = false
    @State private var isAmountError = false

    init(
        groupDetails: [GroupDetailUiModel],
        initialGroupId: Int64? = nil,
        initialTransfer: SuggestedTransfer? = nil,
        onInviteFriends: ((Int64) -> Void)? = nil,
        onDismiss: @escaping () -> Void,
        onConfirmSettlement: @escaping (Int64, Int64, Int64, Int64, String, CurrencyOption) -> Void
    ) {
        self.groupDetails = groupDetails
        self.initialGroupId = initialGroupId
        self.initialTransfer = initialTransfer
        self.onInviteFriends = onInviteFriends
        self.onDismiss = onDismiss
        self.onConfirmSettlement = onConfirmSettlement

        let initialDetail = groupDetails.first { $0.summary.id == initialGroupId }
            ?? groupDetails.first { !$0.suggestedTransfers.isEmpty }
            ?? groupDetails[0]
        let defaultTransfer = initialTransfer
            ?? initialDetail.suggestedTransfers.first { $0.involvesCurrentUser }
            ?? initialDetail.suggestedTransfers.first
        let selfId = initialDetail.summary.identityMemberId
        let initialPayer = defaultTransfer?.fromMemberId ?? selfId
        let initialReceiver = defaultTransfer?.toMemberId
            ?? initialDetail.summary.members.first { $0.id != initialPayer }?.id
            ?? selfId
        let initialCurrency = defaultTransfer?.currency ?? initialDetail.summary.currency

        _selectedGroupId = State(initialValue: initialDetail.summary.id)
        _selectedCurrency = State(initialValue: initialCurrency)
        _payerId = State(initialValue: initialPayer)
        _receiverId = State(initialValue: initialReceiver)
        _amountText = State(initialValue: defaultTransfer.map {
            CurrencyFormatter.centsToInputString($0.amountCents, currency: initialCurrency)
        } ?? "")
    }

    private var activeDetail: GroupDetailUiModel {
        groupDetails.first { $0.summary.id == selectedGroupId } ?? groupDetails[0]
    }

    var body: some View {
        let currency = selectedCurrency
        let members = activeDetail.summary.members
        let isSoloTrip = members.count <= 1

        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 14) {
                    Text("This records a balance adjustment only. No payment is sent.")
                        .font(.system(size: 13))
                        .foregroundStyle(c.muted)

                    VStack(alignment: .leading, spacing: 6) {
                        Text("Trip")
                            .font(.system(size: 12, weight: .semibold))
                            .foregroundStyle(c.muted)
                        Picker("Trip", selection: $selectedGroupId) {
                            ForEach(groupDetails) { detail in
                                Text(detail.summary.name).tag(detail.summary.id)
                            }
                        }
                        .pickerStyle(.menu)
                        .tint(c.primary)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .padding(10)
                        .background(c.bg)
                        .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                        .overlay(
                            RoundedRectangle(cornerRadius: 12, style: .continuous)
                                .stroke(c.line, lineWidth: 1)
                        )
                        .onChange(of: selectedGroupId) { _, _ in
                            let detail = activeDetail
                            if let first = detail.suggestedTransfers.first {
                                payerId = first.fromMemberId
                                receiverId = first.toMemberId
                                selectedCurrency = first.currency
                                amountText = CurrencyFormatter.centsToInputString(first.amountCents, currency: first.currency)
                            } else {
                                let selfId = detail.summary.identityMemberId
                                payerId = selfId
                                receiverId = detail.summary.members.first { $0.id != selfId }?.id ?? selfId
                                selectedCurrency = detail.summary.currency
                                amountText = ""
                            }
                            errorMessage = nil
                            isMemberError = false
                            isAmountError = false
                        }
                    }

                    if isSoloTrip {
                        Text("Add another person to record a person-to-person payment, or use Settle whole trip from the trip screen.")
                            .font(.system(size: 13))
                            .foregroundStyle(c.muted)
                            .padding(12)
                            .frame(maxWidth: .infinity, alignment: .leading)
                            .background(c.bg)
                            .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))

                        HStack(spacing: 10) {
                            OxtopusButton(title: "Close", isSecondary: true, action: onDismiss)
                            if let onInviteFriends {
                                OxtopusButton(title: "Invite friends", iconSystemName: "square.and.arrow.up") {
                                    onInviteFriends(activeDetail.summary.id)
                                }
                            }
                        }
                    } else {
                        if !activeDetail.suggestedTransfers.isEmpty {
                            Text("Suggested balances")
                                .font(.system(size: 12, weight: .semibold))
                                .foregroundStyle(c.muted)
                            ScrollView(.horizontal, showsIndicators: false) {
                                HStack(spacing: 8) {
                                    ForEach(activeDetail.suggestedTransfers) { transfer in
                                        let selected = payerId == transfer.fromMemberId &&
                                            receiverId == transfer.toMemberId &&
                                            selectedCurrency == transfer.currency
                                        SoftPillBadge(
                                            text: "\(TripDateFormatter.shortMemberName(transfer.fromMemberName)) → \(TripDateFormatter.shortMemberName(transfer.toMemberName)) (\(CurrencyFormatter.format(transfer.amountCents, currency: transfer.currency)))",
                                            containerColor: selected ? c.mint : c.bg,
                                            contentColor: selected ? c.primary : c.muted
                                        ) {
                                            payerId = transfer.fromMemberId
                                            receiverId = transfer.toMemberId
                                            selectedCurrency = transfer.currency
                                            amountText = CurrencyFormatter.centsToInputString(transfer.amountCents, currency: transfer.currency)
                                            errorMessage = nil
                                            isMemberError = false
                                            isAmountError = false
                                        }
                                    }
                                }
                            }
                        } else {
                            Text(activeDetail.summary.expenseCount == 0
                                 ? "No expenses in this trip yet. You can still record a manual payment below."
                                 : "This trip is already settled. You can still record a custom payment below.")
                                .font(.system(size: 13))
                                .foregroundStyle(c.muted)
                                .padding(12)
                                .frame(maxWidth: .infinity, alignment: .leading)
                                .background(c.bg)
                                .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                                .overlay(
                                    RoundedRectangle(cornerRadius: 12, style: .continuous)
                                        .stroke(c.line, lineWidth: 1)
                                )
                        }

                        HStack(spacing: 10) {
                            if activeDetail.summary.currenciesUsed.count > 1 {
                            ScrollView(.horizontal, showsIndicators: false) {
                                HStack(spacing: 8) {
                                    ForEach(activeDetail.summary.currenciesUsed, id: \.code) { curOption in
                                        let selected = curOption == selectedCurrency
                                        SoftPillBadge(
                                            text: "\(curOption.code) \(curOption.symbol.trimmingCharacters(in: .whitespaces))",
                                            containerColor: selected ? c.mint : c.bg,
                                            contentColor: selected ? c.primary : c.muted
                                        ) {
                                            selectedCurrency = curOption
                                        }
                                    }
                                }
                            }
                        }

                        VStack(alignment: .leading, spacing: 4) {
                                Text("Who paid")
                                    .font(.system(size: 12, weight: .semibold))
                                    .foregroundStyle(isMemberError ? c.debt : c.muted)
                                Picker("Payer", selection: $payerId) {
                                    ForEach(members) { m in
                                        Text(m.id == activeDetail.summary.identityMemberId ? "You" : m.name).tag(m.id)
                                    }
                                }
                                .pickerStyle(.menu)
                                .tint(c.primary)
                                .padding(8)
                                .frame(maxWidth: .infinity, alignment: .leading)
                                .background(c.bg)
                                .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                                .overlay(
                                    RoundedRectangle(cornerRadius: 12, style: .continuous)
                                        .stroke(isMemberError ? c.debt : c.line, lineWidth: isMemberError ? 1.5 : 1)
                                )
                                .onChange(of: payerId) { _, newPayer in
                                    if newPayer == receiverId, let other = members.first(where: { $0.id != newPayer }) {
                                        receiverId = other.id
                                    }
                                    isMemberError = false
                                    errorMessage = nil
                                }
                            }

                            if activeDetail.summary.currenciesUsed.count > 1 {
                            ScrollView(.horizontal, showsIndicators: false) {
                                HStack(spacing: 8) {
                                    ForEach(activeDetail.summary.currenciesUsed, id: \.code) { curOption in
                                        let selected = curOption == selectedCurrency
                                        SoftPillBadge(
                                            text: "\(curOption.code) \(curOption.symbol.trimmingCharacters(in: .whitespaces))",
                                            containerColor: selected ? c.mint : c.bg,
                                            contentColor: selected ? c.primary : c.muted
                                        ) {
                                            selectedCurrency = curOption
                                        }
                                    }
                                }
                            }
                        }

                        VStack(alignment: .leading, spacing: 4) {
                                Text("Who received")
                                    .font(.system(size: 12, weight: .semibold))
                                    .foregroundStyle(isMemberError ? c.debt : c.muted)
                                Picker("Receiver", selection: $receiverId) {
                                    ForEach(members) { m in
                                        Text(m.id == activeDetail.summary.identityMemberId ? "You" : m.name).tag(m.id)
                                    }
                                }
                                .pickerStyle(.menu)
                                .tint(c.primary)
                                .padding(8)
                                .frame(maxWidth: .infinity, alignment: .leading)
                                .background(c.bg)
                                .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                                .overlay(
                                    RoundedRectangle(cornerRadius: 12, style: .continuous)
                                        .stroke(isMemberError ? c.debt : c.line, lineWidth: isMemberError ? 1.5 : 1)
                                )
                                .onChange(of: receiverId) { _, newReceiver in
                                    if newReceiver == payerId, let other = members.first(where: { $0.id != newReceiver }) {
                                        payerId = other.id
                                    }
                                    isMemberError = false
                                    errorMessage = nil
                                }
                            }
                        }

                        if activeDetail.summary.currenciesUsed.count > 1 {
                            ScrollView(.horizontal, showsIndicators: false) {
                                HStack(spacing: 8) {
                                    ForEach(activeDetail.summary.currenciesUsed, id: \.code) { curOption in
                                        let selected = curOption == selectedCurrency
                                        SoftPillBadge(
                                            text: "\(curOption.code) \(curOption.symbol.trimmingCharacters(in: .whitespaces))",
                                            containerColor: selected ? c.mint : c.bg,
                                            contentColor: selected ? c.primary : c.muted
                                        ) {
                                            selectedCurrency = curOption
                                        }
                                    }
                                }
                            }
                        }

                        VStack(alignment: .leading, spacing: 4) {
                            Text("Amount (\(currency.code))")
                                .font(.system(size: 12, weight: .semibold))
                                .foregroundStyle(isAmountError ? c.debt : c.muted)
                            TextField("0.00", text: $amountText)
                                .keyboardType(.decimalPad)
                                .font(.system(size: 20, weight: .bold))
                                .foregroundStyle(c.ink)
                                .padding(12)
                                .background(c.bg)
                                .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                                .overlay(
                                    RoundedRectangle(cornerRadius: 12, style: .continuous)
                                        .stroke(isAmountError ? c.debt : c.line, lineWidth: isAmountError ? 1.5 : 1)
                                )
                                .onChange(of: amountText) { _, _ in
                                    isAmountError = false
                                    errorMessage = nil
                                }
                        }

                        if activeDetail.summary.currenciesUsed.count > 1 {
                            ScrollView(.horizontal, showsIndicators: false) {
                                HStack(spacing: 8) {
                                    ForEach(activeDetail.summary.currenciesUsed, id: \.code) { curOption in
                                        let selected = curOption == selectedCurrency
                                        SoftPillBadge(
                                            text: "\(curOption.code) \(curOption.symbol.trimmingCharacters(in: .whitespaces))",
                                            containerColor: selected ? c.mint : c.bg,
                                            contentColor: selected ? c.primary : c.muted
                                        ) {
                                            selectedCurrency = curOption
                                        }
                                    }
                                }
                            }
                        }

                        VStack(alignment: .leading, spacing: 4) {
                            Text("Notes (optional)")
                                .font(.system(size: 12, weight: .semibold))
                                .foregroundStyle(c.muted)
                            TextField("Cash, bank transfer…", text: $notes)
                                .foregroundStyle(c.ink)
                                .padding(12)
                                .background(c.bg)
                                .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                                .overlay(
                                    RoundedRectangle(cornerRadius: 12, style: .continuous)
                                        .stroke(c.line, lineWidth: 1)
                                )
                        }

                        if let errorMessage {
                            Text(errorMessage)
                                .font(.system(size: 12, weight: .semibold))
                                .foregroundStyle(c.debt)
                        }

                        if let parsedAmount = CurrencyFormatter.parseInputToCents(amountText, currency: currency),
                           parsedAmount > 0,
                           let payerMember = members.first(where: { $0.id == payerId }),
                           let receiverMember = members.first(where: { $0.id == receiverId }),
                           payerMember.id != receiverMember.id {
                            Text("Record \(payerMember.firstName) paying \(receiverMember.firstName) \(CurrencyFormatter.format(parsedAmount, currency: currency))")
                                .font(.system(size: 13, weight: .semibold))
                                .foregroundStyle(c.primary)
                        }

                        HStack(spacing: 10) {
                            OxtopusButton(title: "Cancel", isSecondary: true, action: onDismiss)
                            OxtopusButton(title: "Record payment") {
                                guard payerId != receiverId else {
                                    isMemberError = true
                                    errorMessage = "Payer and receiver must be different."
                                    return
                                }
                                guard let cents = CurrencyFormatter.parseInputToCents(amountText, currency: currency), cents > 0 else {
                                    isAmountError = true
                                    errorMessage = CurrencyFormatter.validateAmountInput(amountText, currency: currency) ?? "Enter a valid amount."
                                    return
                                }
                                onConfirmSettlement(
                                    activeDetail.summary.id,
                                    payerId,
                                    receiverId,
                                    cents,
                                    notes.trimmingCharacters(in: .whitespacesAndNewlines),
                                    selectedCurrency
                                )
                            }
                        }
                    }
                }
                .padding(20)
            }
            .background(c.card.ignoresSafeArea())
            .navigationTitle("Record a settlement")
            .navigationBarTitleDisplayMode(.inline)
        }
        .presentationDragIndicator(.visible)
        .presentationBackground(c.card)
    }
}
