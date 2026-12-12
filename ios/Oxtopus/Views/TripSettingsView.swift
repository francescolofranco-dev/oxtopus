import OxtopusCore
import PhotosUI
import SwiftUI
import UIKit

struct TripSettingsView: View {
    @Environment(\.oxtopusColors) private var c
    let detail: GroupDetailUiModel
    let onBack: () -> Void
    let onSaveTripDetails: (String, CurrencyOption, String?) -> Void
    let onInviteViaLink: () -> Void
    let onClickMember: (Member) -> Void
    let onToggleSimplifyDebts: (Bool) -> Void
    let onSwitchIdentity: (Int64) -> Void
    let onSettleWholeTrip: () -> Void
    let onReopenTrip: () -> Void
    let onLeaveTrip: () -> Void
    let onDeleteTrip: () -> Void
    var onFetchExchangeRates: () async -> ExchangeRateTable = { CurrencyConverter.fallbackRates }
    var onConvertTripToCurrency: (CurrencyOption, ExchangeRateTable) -> Void = { _, _ in }

    @State private var tripName: String
    @State private var nameError: String?
    @FocusState private var isNameFocused: Bool

    @State private var selectedPhotoItem: PhotosPickerItem?
    @State private var showPhotoPicker = false
    @State private var showPhotoOptions = false
    @State private var pendingCropImage: UIImage?

    @State private var showLearnMore = false
    @State private var showSwitchIdentity = false
    @State private var showSettleWholeTripConfirm = false
    @State private var showLeaveConfirm = false
    @State private var showDeleteConfirm = false
    @State private var pendingCurrencyChange: CurrencyOption?
    @State private var fetchedRatesForChange: ExchangeRateTable?
    @State private var isFetchingRatesForChange = false
    @State private var blockedTitle: String?
    @State private var blockedMessage: String?

    init(
        detail: GroupDetailUiModel,
        onBack: @escaping () -> Void,
        onSaveTripDetails: @escaping (String, CurrencyOption, String?) -> Void,
        onInviteViaLink: @escaping () -> Void,
        onClickMember: @escaping (Member) -> Void,
        onToggleSimplifyDebts: @escaping (Bool) -> Void,
        onSwitchIdentity: @escaping (Int64) -> Void,
        onSettleWholeTrip: @escaping () -> Void,
        onReopenTrip: @escaping () -> Void,
        onLeaveTrip: @escaping () -> Void,
        onDeleteTrip: @escaping () -> Void,
        onFetchExchangeRates: @escaping () async -> ExchangeRateTable = { CurrencyConverter.fallbackRates },
        onConvertTripToCurrency: @escaping (CurrencyOption, ExchangeRateTable) -> Void = { _, _ in }
    ) {
        self.detail = detail
        self.onBack = onBack
        self.onSaveTripDetails = onSaveTripDetails
        self.onInviteViaLink = onInviteViaLink
        self.onClickMember = onClickMember
        self.onToggleSimplifyDebts = onToggleSimplifyDebts
        self.onSwitchIdentity = onSwitchIdentity
        self.onSettleWholeTrip = onSettleWholeTrip
        self.onReopenTrip = onReopenTrip
        self.onLeaveTrip = onLeaveTrip
        self.onDeleteTrip = onDeleteTrip
        self.onFetchExchangeRates = onFetchExchangeRates
        self.onConvertTripToCurrency = onConvertTripToCurrency
        _tripName = State(initialValue: detail.summary.name)
    }

    private var trimmedName: String {
        TripNameFormatter.capitalizeWords(tripName.trimmingCharacters(in: .whitespacesAndNewlines))
    }

    private var hasUnsavedName: Bool {
        trimmedName != detail.summary.name
    }

    private var currentValidName: String {
        trimmedName.isEmpty ? detail.summary.name : trimmedName
    }

    private func saveNameIfValid() {
        let trip = detail.summary
        guard !trimmedName.isEmpty else {
            nameError = "Enter a trip name"
            isNameFocused = true
            return
        }
        isNameFocused = false
        onSaveTripDetails(trimmedName, trip.currency, trip.customPhotoPath)
    }

    private func handleBack() {
        let trip = detail.summary
        if hasUnsavedName && !trimmedName.isEmpty {
            onSaveTripDetails(trimmedName, trip.currency, trip.customPhotoPath)
        }
        onBack()
    }

    var body: some View {
        let trip = detail.summary
        let currency = trip.currency
        let orderedMembers = trip.members.sorted { lhs, rhs in
            let lSelf = lhs.id == trip.identityMemberId
            let rSelf = rhs.id == trip.identityMemberId
            if lSelf != rSelf { return lSelf }
            return lhs.name.lowercased() < rhs.name.lowercased()
        }
        let paidCounts = Dictionary(
            detail.activities.filter { !$0.isSettlement }.map { ($0.paidByMemberId, 1) },
            uniquingKeysWith: +
        )

        ScrollView {
            VStack(alignment: .leading, spacing: 14) {
                HStack(spacing: 10) {
                    Button(action: handleBack) {
                        Image(systemName: "chevron.left")
                            .font(.system(size: 16, weight: .bold))
                            .foregroundStyle(c.ink)
                            .frame(width: 40, height: 40)
                            .background(c.card)
                            .clipShape(Circle())
                            .overlay(Circle().stroke(c.line, lineWidth: 1))
                    }
                    .buttonStyle(.plain)
                    Text("Trip settings")
                        .font(.system(size: 20, weight: .semibold))
                        .foregroundStyle(c.ink)
                    Spacer()
                    if hasUnsavedName {
                        Button(action: saveNameIfValid) {
                            Text("Save")
                                .font(.system(size: 13, weight: .bold))
                                .foregroundStyle(trimmedName.isEmpty ? c.muted : c.onPrimary)
                                .padding(.horizontal, 16)
                                .padding(.vertical, 8)
                                .background(trimmedName.isEmpty ? c.mint : c.primary)
                                .clipShape(Capsule())
                                .overlay(
                                    Capsule().stroke(trimmedName.isEmpty ? c.mintBorder : Color.clear, lineWidth: 1)
                                )
                        }
                        .buttonStyle(.plain)
                    }
                }
                .padding(.horizontal, 18)
                .padding(.top, 8)

                // Unified Inline Trip Details Card (cover photo, trip name, currency)
                tripDetailsCard(trip: trip, currency: currency)

                Text("Trip members")
                    .font(.system(size: 13, weight: .semibold))
                    .foregroundStyle(c.muted)
                    .padding(.horizontal, 18)

                actionRow(icon: "link", tint: c.ink, label: "Invite via link", action: onInviteViaLink)

                ForEach(orderedMembers) { member in
                    let isSelf = member.id == trip.identityMemberId
                    let displayName = isSelf
                        ? (member.name.caseInsensitiveCompare("You") == .orderedSame ? "You" : "\(member.name) (you)")
                        : member.name
                    let paidCount = paidCounts[member.id] ?? 0
                    let subtitle: String = {
                        if paidCount > 0 && isSelf { return "Admin · Paid \(paidCount) \(paidCount == 1 ? "expense" : "expenses")" }
                        if paidCount > 0 { return "Paid \(paidCount) \(paidCount == 1 ? "expense" : "expenses")" }
                        return isSelf ? "Admin" : "Trip member"
                    }()
                    let balance = detail.memberBalances[member.id] ?? 0

                    Button {
                        onClickMember(member)
                    } label: {
                        HStack(spacing: 14) {
                            MemberAvatar(
                                initials: member.initials,
                                colorTheme: member.avatarColorKey,
                                size: 40,
                                avatarPhotoPath: member.avatarPhotoPath
                            )
                            VStack(alignment: .leading, spacing: 2) {
                                Text(displayName)
                                    .font(.system(size: 16, weight: .medium))
                                    .foregroundStyle(c.ink)
                                    .lineLimit(1)
                                Text(subtitle)
                                    .font(.system(size: 13))
                                    .foregroundStyle(c.muted)
                                    .lineLimit(1)
                            }
                            Spacer()
                            let memberBalancesMap = detail.memberBalancesByCurrency
                                .mapValues { $0.value[member.id] ?? 0 }
                                .filter { $0.value != 0 }
                            if trip.isMultiCurrency && !memberBalancesMap.isEmpty {
                                let posMap = memberBalancesMap.filter { $0.value > 0 }
                                let negMap = memberBalancesMap.filter { $0.value < 0 }.mapValues { -$0 }
                                VStack(alignment: .trailing, spacing: 2) {
                                    if !posMap.isEmpty {
                                        Text("gets back \(CurrencyConverter.formatMultiCurrencyAmounts(posMap, primaryCurrency: currency))")
                                            .font(.system(size: 12, weight: .semibold))
                                            .foregroundStyle(c.primary)
                                    }
                                    if !negMap.isEmpty {
                                        Text("owes \(CurrencyConverter.formatMultiCurrencyAmounts(negMap, primaryCurrency: currency))")
                                            .font(.system(size: 12, weight: .semibold))
                                            .foregroundStyle(c.debt)
                                    }
                                }
                            } else if balance != 0 {
                                VStack(alignment: .trailing, spacing: 1) {
                                    Text(balance < 0 ? "owes" : "gets back")
                                        .font(.system(size: 12))
                                        .foregroundStyle(balance < 0 ? c.debt : c.primary)
                                    Text(CurrencyFormatter.format(abs(balance), currency: currency))
                                        .font(.system(size: 15, weight: .semibold))
                                        .foregroundStyle(balance < 0 ? c.debt : c.primary)
                                }
                            }
                        }
                        .padding(.horizontal, 18)
                        .padding(.vertical, 8)
                    }
                    .buttonStyle(.plain)
                }

                Text("Advanced settings")
                    .font(.system(size: 13, weight: .semibold))
                    .foregroundStyle(c.muted)
                    .padding(.horizontal, 18)
                    .padding(.top, 8)

                HStack(alignment: .top, spacing: 14) {
                    Image(systemName: "arrow.triangle.branch")
                        .font(.system(size: 18))
                        .foregroundStyle(c.muted)
                        .frame(width: 40, alignment: .leading)
                        .padding(.top, 2)

                    VStack(alignment: .leading, spacing: 4) {
                        Text("Simplify trip debts")
                            .font(.system(size: 16, weight: .medium))
                            .foregroundStyle(c.ink)
                        Button {
                            showLearnMore = true
                        } label: {
                            (Text("Automatically combines debts to reduce the total number of repayments between trip members. ").foregroundColor(c.muted)
                                + Text("Learn more").foregroundColor(c.primary).fontWeight(.semibold))
                                .font(.system(size: 13))
                                .multilineTextAlignment(.leading)
                        }
                        .buttonStyle(.plain)
                    }

                    Spacer()

                    Toggle("", isOn: Binding(
                        get: { trip.simplifyDebts },
                        set: { onToggleSimplifyDebts($0) }
                    ))
                    .labelsHidden()
                    .tint(c.primary)
                }
                .padding(.horizontal, 18)
                .padding(.vertical, 8)

                if trip.members.count > 1 {
                    Button {
                        showSwitchIdentity = true
                    } label: {
                        HStack(spacing: 14) {
                            Image(systemName: "person.fill")
                                .font(.system(size: 18))
                                .foregroundStyle(c.muted)
                                .frame(width: 40, alignment: .leading)
                            VStack(alignment: .leading, spacing: 2) {
                                Text("Viewing as \(trip.identityMemberName)")
                                    .font(.system(size: 16, weight: .medium))
                                    .foregroundStyle(c.ink)
                                Text("Switch whose balances are shown as yours")
                                    .font(.system(size: 13))
                                    .foregroundStyle(c.muted)
                            }
                            Spacer()
                        }
                        .padding(.horizontal, 18)
                        .padding(.vertical, 10)
                    }
                    .buttonStyle(.plain)
                }

                let canReopen = trip.isSettled && trip.isManuallySettled && (trip.members.count <= 1 || trip.expenseCount == 0)
                if !trip.isSettled {
                    Button {
                        showSettleWholeTripConfirm = true
                    } label: {
                        HStack(spacing: 14) {
                            Image(systemName: "checkmark.circle")
                                .font(.system(size: 18))
                                .foregroundStyle(c.primary)
                                .frame(width: 40, alignment: .leading)
                            VStack(alignment: .leading, spacing: 2) {
                                Text("Settle whole trip")
                                    .font(.system(size: 16, weight: .medium))
                                    .foregroundStyle(c.primary)
                                Text(detail.suggestedTransfers.isEmpty
                                    ? "Mark this trip as settled once all payments are sorted out"
                                    : "Mark all \(detail.suggestedTransfers.count) remaining \(detail.suggestedTransfers.count == 1 ? "payment" : "payments") as settled outside Oxtopus")
                                    .font(.system(size: 13))
                                    .foregroundStyle(c.muted)
                            }
                            Spacer()
                        }
                        .padding(.horizontal, 18)
                        .padding(.vertical, 10)
                    }
                    .buttonStyle(.plain)
                } else if canReopen {
                    Button(action: onReopenTrip) {
                        HStack(spacing: 14) {
                            Image(systemName: "arrow.uturn.backward.circle")
                                .font(.system(size: 18))
                                .foregroundStyle(c.primary)
                                .frame(width: 40, alignment: .leading)
                            VStack(alignment: .leading, spacing: 2) {
                                Text("Reopen trip")
                                    .font(.system(size: 16, weight: .medium))
                                    .foregroundStyle(c.primary)
                                Text("Move this trip back to Open trips")
                                    .font(.system(size: 13))
                                    .foregroundStyle(c.muted)
                            }
                            Spacer()
                        }
                        .padding(.horizontal, 18)
                        .padding(.vertical, 10)
                    }
                    .buttonStyle(.plain)
                } else {
                    HStack(spacing: 14) {
                        Image(systemName: "checkmark.circle.fill")
                            .font(.system(size: 18))
                            .foregroundStyle(c.primary)
                            .frame(width: 40, alignment: .leading)
                        VStack(alignment: .leading, spacing: 2) {
                            Text("Trip settled")
                                .font(.system(size: 16, weight: .medium))
                                .foregroundStyle(c.ink)
                            Text("All balances in this trip are settled")
                                .font(.system(size: 13))
                                .foregroundStyle(c.muted)
                        }
                        Spacer()
                    }
                    .padding(.horizontal, 18)
                    .padding(.vertical, 10)
                }

                actionRow(icon: "rectangle.portrait.and.arrow.right", tint: c.debt, label: "Leave trip") {
                    switch TripAdminRules.checkCanLeaveTrip(detail: detail) {
                    case .allowed: showLeaveConfirm = true
                    case .blocked(let reason):
                        blockedTitle = "Cannot leave trip"
                        blockedMessage = reason
                    }
                }

                actionRow(icon: "trash", tint: c.debt, label: "Delete trip") {
                    switch TripAdminRules.checkCanDeleteTrip(detail: detail) {
                    case .allowed: showDeleteConfirm = true
                    case .blocked(let reason):
                        blockedTitle = "Cannot delete trip"
                        blockedMessage = reason
                    }
                }
            }
            .padding(.bottom, 32)
        }
        .background(c.bg.ignoresSafeArea())
        .alert("Simplify trip debts", isPresented: $showLearnMore) {
            Button("Got it", role: .cancel) {}
        } message: {
            Text("When enabled, Oxtopus combines overlapping debts across everyone in the trip into the fewest possible repayments without changing anyone's net balance.")
        }
        .confirmationDialog("Who are you in this trip?", isPresented: $showSwitchIdentity, titleVisibility: .visible) {
            ForEach(trip.members) { member in
                Button(member.id == trip.identityMemberId ? "\(member.name) (Active)" : member.name) {
                    onSwitchIdentity(member.id)
                }
            }
            Button("Cancel", role: .cancel) {}
        }
        .alert("Settle whole trip?", isPresented: $showSettleWholeTripConfirm) {
            Button("Confirm", action: onSettleWholeTrip)
            Button("Cancel", role: .cancel) {}
        } message: {
            Text("This will mark all remaining balances in \(trip.name) as settled outside Oxtopus.")
        }
        .alert("Leave trip?", isPresented: $showLeaveConfirm) {
            Button("Leave", role: .destructive, action: onLeaveTrip)
            Button("Cancel", role: .cancel) {}
        } message: {
            Text("Leave \"\(trip.name)\"? This removes the trip and its local expenses from this device.")
        }
        .alert("Delete trip?", isPresented: $showDeleteConfirm) {
            Button("Delete", role: .destructive, action: onDeleteTrip)
            Button("Cancel", role: .cancel) {}
        } message: {
            Text("Delete \"\(trip.name)\"? This cannot be undone.")
        }
        .alert(blockedTitle ?? "", isPresented: Binding(
            get: { blockedTitle != nil },
            set: { if !$0 { blockedTitle = nil; blockedMessage = nil } }
        )) {
            Button("OK", role: .cancel) {}
        } message: {
            Text(blockedMessage ?? "")
        }
        .onChange(of: trip.name) { _, newName in
            if !isNameFocused {
                tripName = newName
            }
        }
        .confirmationDialog("Trip cover photo", isPresented: $showPhotoOptions) {
            Button("Change photo") { showPhotoPicker = true }
            if trip.customPhotoPath != nil {
                Button("Remove photo", role: .destructive) {
                    PhotoStorageService.deletePhotoIfInternal(trip.customPhotoPath)
                    onSaveTripDetails(currentValidName, trip.currency, nil)
                }
            }
            Button("Cancel", role: .cancel) {}
        }
        .photosPicker(isPresented: $showPhotoPicker, selection: $selectedPhotoItem, matching: .images)
        .onChange(of: selectedPhotoItem) { _, item in
            guard let item else { return }
            Task {
                if let data = try? await item.loadTransferable(type: Data.self),
                   let image = UIImage(data: data) {
                    pendingCropImage = image
                }
                selectedPhotoItem = nil
            }
        }
        .sheet(item: Binding(
            get: { pendingCropImage.map { IdentifiableImage(image: $0) } },
            set: { if $0 == nil { pendingCropImage = nil } }
        )) { item in
            PhotoCropSheet(
                sourceImage: item.image,
                shape: .coverBanner,
                previewTitle: currentValidName,
                filePrefix: "trip",
                onDismiss: { pendingCropImage = nil },
                onPhotoSaved: { savedPath in
                    if trip.customPhotoPath != savedPath {
                        PhotoStorageService.deletePhotoIfInternal(trip.customPhotoPath)
                    }
                    pendingCropImage = nil
                    onSaveTripDetails(currentValidName, trip.currency, savedPath)
                }
            )
        }
        .alert(
            "Change trip currency?",
            isPresented: Binding(
                get: { pendingCurrencyChange != nil },
                set: { if !$0 { pendingCurrencyChange = nil } }
            ),
            presenting: pendingCurrencyChange
        ) { newCurrency in
            Button("Convert all to \(newCurrency.code)") {
                let rates = fetchedRatesForChange ?? CurrencyConverter.fallbackRates
                pendingCurrencyChange = nil
                onConvertTripToCurrency(newCurrency, rates)
            }
            .disabled(isFetchingRatesForChange)
            Button("Only change default") {
                pendingCurrencyChange = nil
                onSaveTripDetails(currentValidName, newCurrency, trip.customPhotoPath)
            }
            Button("Cancel", role: .cancel) {
                pendingCurrencyChange = nil
            }
        } message: { newCurrency in
            if let rates = fetchedRatesForChange {
                let source = rates.isFallback ? rates.date : "ECB · \(rates.date)"
                Text("Convert existing expenses to \(newCurrency.code) using \(source) (\(CurrencyConverter.formatRate(from: currency, to: newCurrency, table: rates))), or only change the default currency for new expenses.")
            } else {
                Text("Fetching live ECB exchange rate… You can convert existing expenses to \(newCurrency.code) or only change the default currency.")
            }
        }
    }

    private func actionRow(icon: String, tint: Color, label: String, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            HStack(spacing: 14) {
                Image(systemName: icon)
                    .font(.system(size: 18))
                    .foregroundStyle(tint)
                    .frame(width: 40, alignment: .leading)
                Text(label)
                    .font(.system(size: 16, weight: .medium))
                    .foregroundStyle(tint)
                Spacer()
            }
            .padding(.horizontal, 18)
            .padding(.vertical, 12)
        }
        .buttonStyle(.plain)
    }

    @ViewBuilder
    private func tripDetailsCard(trip: GroupSummary, currency: CurrencyOption) -> some View {
        VStack(alignment: .leading, spacing: 16) {
            HStack(spacing: 16) {
                Button {
                    if trip.customPhotoPath == nil {
                        showPhotoPicker = true
                    } else {
                        showPhotoOptions = true
                    }
                } label: {
                    ZStack(alignment: .bottomTrailing) {
                        CategoryTile(
                            iconKey: trip.icon,
                            colorTheme: trip.colorTheme,
                            size: 72,
                            cornerRadius: 18,
                            iconSize: 28,
                            customPhotoPath: trip.customPhotoPath
                        )
                        Image(systemName: "camera.fill")
                            .font(.system(size: 11, weight: .bold))
                            .foregroundStyle(c.onPrimary)
                            .frame(width: 26, height: 26)
                            .background(c.primary)
                            .clipShape(Circle())
                            .overlay(Circle().stroke(c.card, lineWidth: 2))
                            .offset(x: 4, y: 4)
                    }
                }
                .buttonStyle(.plain)

                VStack(alignment: .leading, spacing: 4) {
                    Text("TRIP NAME")
                        .font(.system(size: 10, weight: .bold))
                        .tracking(0.6)
                        .foregroundStyle(nameError != nil ? c.debt : (isNameFocused ? c.primary : c.muted))

                    HStack(spacing: 8) {
                        TextField("Enter trip name", text: $tripName)
                            .textInputAutocapitalization(.words)
                            .submitLabel(.done)
                            .focused($isNameFocused)
                            .font(.system(size: 19, weight: .bold))
                            .foregroundStyle(c.ink)
                            .onChange(of: tripName) { _, newValue in
                                let cap = TripNameFormatter.capitalizeWords(newValue)
                                if cap != newValue { tripName = cap }
                                nameError = nil
                            }
                            .onSubmit { saveNameIfValid() }

                        Image(systemName: "pencil")
                            .font(.system(size: 14, weight: .semibold))
                            .foregroundStyle(nameError != nil ? c.debt : (isNameFocused ? c.primary : c.muted))
                    }

                    Rectangle()
                        .fill(nameError != nil ? c.debt : (isNameFocused ? c.primary : c.line))
                        .frame(height: (isNameFocused || nameError != nil) ? 2 : 1.5)

                    if let nameError {
                        Text(nameError)
                            .font(.system(size: 12, weight: .semibold))
                            .foregroundStyle(c.debt)
                            .padding(.top, 2)
                    }
                }
            }

            VStack(alignment: .leading, spacing: 8) {
                Text("Currency")
                    .font(.system(size: 12, weight: .semibold))
                    .foregroundStyle(c.muted)

                LazyVGrid(columns: [GridItem(.adaptive(minimum: 84), spacing: 8)], spacing: 8) {
                    ForEach(CurrencyOption.allCases, id: \.code) { option in
                        let selected = option == currency
                        Button {
                            guard option != currency else { return }
                            if detail.activities.isEmpty {
                                onSaveTripDetails(currentValidName, option, trip.customPhotoPath)
                            } else {
                                pendingCurrencyChange = option
                                fetchedRatesForChange = nil
                                isFetchingRatesForChange = true
                                Task {
                                    fetchedRatesForChange = await onFetchExchangeRates()
                                    isFetchingRatesForChange = false
                                }
                            }
                        } label: {
                            Text("\(option.code) \(option.symbol.trimmingCharacters(in: .whitespaces))")
                                .font(.system(size: 12, weight: .bold))
                                .foregroundStyle(selected ? c.primary : c.muted)
                                .frame(maxWidth: .infinity)
                                .padding(.horizontal, 10)
                                .padding(.vertical, 7)
                                .background(selected ? c.mint : c.bg)
                                .clipShape(Capsule())
                                .overlay(Capsule().stroke(selected ? c.primary : c.line, lineWidth: 1))
                        }
                        .buttonStyle(.plain)
                    }
                }
            }
        }
        .padding(16)
        .background(c.card)
        .clipShape(RoundedRectangle(cornerRadius: 18, style: .continuous))
        .overlay(RoundedRectangle(cornerRadius: 18, style: .continuous).stroke(c.line, lineWidth: 1))
        .padding(.horizontal, 18)
    }
}
