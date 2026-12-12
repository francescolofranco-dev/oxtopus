import OxtopusCore
import PhotosUI
import SwiftUI

private enum ExpenseSheetType: Identifiable {
    case category, payer, split, receipt, note
    var id: Self { self }
}

struct AddEditExpenseView: View {
    @Environment(\.oxtopusColors) private var c
    let trip: GroupSummary
    let editingExpense: ActivityItemUiModel?
    let defaultSplitType: SplitType
    let onDismiss: () -> Void
    let onSave: (Int64?, Int64, String, Int64, Int64, SplitType, IconKey, [Int64: Int64], String, String?, Int64?, CurrencyOption) -> Void

    @State private var selectedCurrency: CurrencyOption
    @State private var descriptionText: String
    @State private var amountText: String
    @State private var notes: String
    @State private var receiptPhotoPath: String?
    @State private var categoryIcon: IconKey
    @State private var categoryPinned: Bool
    @State private var selectedDate: Date
    @State private var paidByMemberId: Int64
    @State private var splitType: SplitType

    @State private var equalIncluded: [Int64: Bool]
    @State private var exactInputs: [Int64: String]
    @State private var percentInputs: [Int64: String]
    @State private var shareInputs: [Int64: Int]

    @State private var activeSheet: ExpenseSheetType?
    @State private var showDatePicker = false
    @State private var showReceiptLightbox = false
    @State private var showCamera = false
    @State private var showPhotoPicker = false
    @State private var selectedPhotoItem: PhotosPickerItem?
    @State private var pendingCropImage: UIImage?
    @State private var errorMessage: String?
    @State private var isDescriptionError = false
    @State private var isAmountError = false

    private let initialReceiptPath: String?

    init(
        trip: GroupSummary,
        editingExpense: ActivityItemUiModel? = nil,
        defaultSplitType: SplitType = .equal,
        onDismiss: @escaping () -> Void,
        onSave: @escaping (Int64?, Int64, String, Int64, Int64, SplitType, IconKey, [Int64: Int64], String, String?, Int64?, CurrencyOption) -> Void
    ) {
        self.trip = trip
        self.editingExpense = editingExpense
        self.defaultSplitType = defaultSplitType
        self.onDismiss = onDismiss
        self.onSave = onSave

        let currency = editingExpense?.currency ?? trip.currency
        _selectedCurrency = State(initialValue: currency)
        _descriptionText = State(initialValue: editingExpense?.description ?? "")
        _amountText = State(initialValue: editingExpense.map {
            CurrencyFormatter.centsToInputString($0.totalAmountCents, currency: currency)
        } ?? "")
        _notes = State(initialValue: editingExpense?.notes ?? "")
        self.initialReceiptPath = editingExpense?.receiptPhotoPath
        _receiptPhotoPath = State(initialValue: editingExpense?.receiptPhotoPath)
        _categoryIcon = State(initialValue: editingExpense?.categoryIcon ?? .receipt)
        _categoryPinned = State(initialValue: editingExpense != nil)
        _selectedDate = State(initialValue: editingExpense.map {
            Date(timeIntervalSince1970: TimeInterval($0.createdAtEpochMs) / 1000.0)
        } ?? Date())

        let initialPayer = editingExpense?.paidByMemberId ?? trip.identityMemberId
        let validPayer = trip.members.contains { $0.id == initialPayer }
            ? initialPayer
            : (trip.members.first { $0.id == trip.identityMemberId }?.id ?? trip.members.first?.id ?? 1)
        _paidByMemberId = State(initialValue: validPayer)
        _splitType = State(initialValue: editingExpense?.splitType ?? defaultSplitType)

        let existingIds = editingExpense.map { Set($0.shares.map(\.member.id)) }
        var eq: [Int64: Bool] = [:]
        var ex: [Int64: String] = [:]
        var pct: [Int64: String] = [:]
        var sh: [Int64: Int] = [:]

        let existingShareMap = Dictionary(
            uniqueKeysWithValues: (editingExpense?.shares ?? []).map { ($0.member.id, $0.owedAmountCents) }
        )

        for (idx, m) in trip.members.enumerated() {
            eq[m.id] = existingIds?.contains(m.id) ?? true
            let cents = existingShareMap[m.id] ?? 0
            ex[m.id] = cents > 0 ? CurrencyFormatter.centsToInputString(cents, currency: currency) : ""

            if let edit = editingExpense, edit.splitType == .percent, edit.totalAmountCents > 0 {
                let p = Double(cents) * 100.0 / Double(edit.totalAmountCents)
                pct[m.id] = Self.trimTrailingZeros(String(format: "%.2f", locale: Locale(identifier: "en_US_POSIX"), p))
            } else {
                let n = max(1, trip.members.count)
                let basePct = 100.0 / Double(n)
                let val = idx == 0 ? (100.0 - basePct * Double(n - 1)) : basePct
                pct[m.id] = Self.trimTrailingZeros(String(format: "%.2f", locale: Locale(identifier: "en_US_POSIX"), val))
            }

            sh[m.id] = (existingIds == nil || existingIds?.contains(m.id) == true) ? 1 : 0
        }

        _equalIncluded = State(initialValue: eq)
        _exactInputs = State(initialValue: ex)
        _percentInputs = State(initialValue: pct)
        _shareInputs = State(initialValue: sh)
    }

    private static func trimTrailingZeros(_ s: String) -> String {
        var out = s
        if out.contains(".") {
            while out.hasSuffix("0") { out.removeLast() }
            if out.hasSuffix(".") { out.removeLast() }
        }
        return out
    }

    private var amountValidation: AmountInputResult {
        CurrencyFormatter.validateAndParseInput(amountText, currency: selectedCurrency)
    }

    private var totalCents: Int64? {
        if case .valid(let cents) = amountValidation { return cents }
        return nil
    }

    private var liveAmountWarning: String? {
        let trimmed = amountText.trimmingCharacters(in: .whitespacesAndNewlines).replacingOccurrences(of: ",", with: ".")
        guard !trimmed.isEmpty,
              let parsed = Decimal(string: trimmed, locale: Locale(identifier: "en_US_POSIX")),
              !parsed.isNaN,
              parsed > 0,
              case .invalid(let msg) = amountValidation else {
            return nil
        }
        return msg
    }

    private var computedSplits: SplitCalculationResult? {
        guard let cents = totalCents, cents > 0 else { return nil }
        switch splitType {
        case .equal:
            let ids = trip.members.filter { equalIncluded[$0.id] == true }.map(\.id)
            return SplitCalculator.calculateEqualSplits(totalCents: cents, participantIds: ids, payerId: paidByMemberId)
        case .exact:
            var map: [Int64: Int64] = [:]
            var invalidMessage: String?
            for m in trip.members {
                let raw = exactInputs[m.id] ?? ""
                let normalized = raw.trimmingCharacters(in: .whitespacesAndNewlines).replacingOccurrences(of: ",", with: ".")
                if normalized.isEmpty || (Decimal(string: normalized, locale: Locale(identifier: "en_US_POSIX")) == 0) {
                    map[m.id] = 0
                } else {
                    switch CurrencyFormatter.validateAndParseInput(raw, currency: selectedCurrency) {
                    case .valid(let exactCents):
                        map[m.id] = exactCents
                    case .invalid(let msg):
                        if invalidMessage == nil { invalidMessage = msg }
                        map[m.id] = 0
                    }
                }
            }
            if let invalidMessage {
                return .error(invalidMessage)
            }
            return SplitCalculator.validateAndBuildExactSplits(totalCents: cents, exactCentsByMember: map)
        case .percent:
            var map: [Int64: Int] = [:]
            for m in trip.members {
                let raw = (percentInputs[m.id] ?? "").replacingOccurrences(of: ",", with: ".")
                let pct = Double(raw) ?? 0
                map[m.id] = Int((pct * 100.0).rounded())
            }
            return SplitCalculator.validateAndBuildPercentSplits(totalCents: cents, basisPointsByMember: map)
        case .shares:
            return SplitCalculator.validateAndBuildShareSplits(totalCents: cents, sharesByMember: shareInputs)
        }
    }

    var body: some View {
        let includedCount = trip.members.filter { equalIncluded[$0.id] == true }.count
        let payerMember = trip.members.first { $0.id == paidByMemberId }
        let payerName = payerMember.map {
            $0.id == trip.identityMemberId ? "You" : $0.firstName
        } ?? "You"
        let trimmedDesc = descriptionText.trimmingCharacters(in: .whitespacesAndNewlines)
        let trimmedNotes = notes.trimmingCharacters(in: .whitespacesAndNewlines)
        let amountPlaceholder = selectedCurrency.decimalDigits == 0 ? "0" : "0.00"

        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 18) {
                    // Quick suggestions
                    if editingExpense == nil && trimmedDesc.isEmpty {
                        ScrollView(.horizontal, showsIndicators: false) {
                            HStack(spacing: 8) {
                                ForEach(ExpenseComposerHelper.quickExpenseSuggestions) { suggestion in
                                    SoftPillBadge(
                                        text: suggestion.label,
                                        containerColor: c.card,
                                        contentColor: c.ink
                                    ) {
                                        descriptionText = suggestion.label
                                        categoryIcon = suggestion.icon
                                        categoryPinned = true
                                        isDescriptionError = false
                                        errorMessage = nil
                                    }
                                }
                            }
                        }
                    }

                    // Category + Description
                    HStack(spacing: 12) {
                        Button { activeSheet = .category } label: {
                            CategoryTile(iconKey: categoryIcon, colorTheme: .mint, size: 48, cornerRadius: 14, iconSize: 20)
                        }
                        .buttonStyle(.plain)

                        TextField("Enter a description", text: $descriptionText)
                            .textInputAutocapitalization(.sentences)
                            .font(.system(size: 18, weight: .semibold))
                            .foregroundStyle(c.ink)
                            .padding(12)
                            .background(c.card)
                            .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
                            .overlay(
                                RoundedRectangle(cornerRadius: 14, style: .continuous)
                                    .stroke(isDescriptionError ? c.debt : c.line, lineWidth: isDescriptionError ? 1.5 : 1)
                            )
                            .onChange(of: descriptionText) { _, newValue in
                                if !categoryPinned {
                                    categoryIcon = ExpenseComposerHelper.inferCategoryIcon(description: newValue)
                                }
                                isDescriptionError = false
                                errorMessage = nil
                            }
                    }

                    // Amount
                    HStack(spacing: 10) {
                        Menu {
                            ForEach(CurrencyOption.allCases, id: \.code) { option in
                                Button {
                                    selectedCurrency = option
                                } label: {
                                    if option == selectedCurrency {
                                        Label(option.displayName, systemImage: "checkmark")
                                    } else {
                                        Text(option.displayName)
                                    }
                                }
                            }
                        } label: {
                            HStack(spacing: 4) {
                                Text(selectedCurrency.symbol.trimmingCharacters(in: .whitespaces))
                                    .font(.system(size: 20, weight: .bold))
                                Image(systemName: "chevron.down")
                                    .font(.system(size: 11, weight: .bold))
                            }
                            .foregroundStyle(isAmountError ? c.debt : c.primary)
                            .padding(.horizontal, 10)
                            .padding(.vertical, 6)
                            .background(c.mint)
                            .clipShape(RoundedRectangle(cornerRadius: 10, style: .continuous))
                            .overlay(
                                RoundedRectangle(cornerRadius: 10, style: .continuous)
                                    .stroke(c.mintBorder, lineWidth: 1)
                            )
                        }
                        TextField(amountPlaceholder, text: $amountText)
                            .keyboardType(.decimalPad)
                            .font(.system(size: 30, weight: .heavy))
                            .foregroundStyle(c.ink)
                            .onChange(of: amountText) { _, _ in
                                isAmountError = false
                                errorMessage = nil
                            }
                    }
                    .padding(16)
                    .background(c.card)
                    .clipShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
                    .overlay(
                        RoundedRectangle(cornerRadius: 16, style: .continuous)
                            .stroke(isAmountError ? c.debt : c.line, lineWidth: isAmountError ? 1.5 : 1)
                    )

                    // Live balance impact pill
                    if let totalCents, totalCents > 0, case let .success(splits) = computedSplits {
                        let impact = ExpenseComposerHelper.calculateBalanceImpact(
                            totalCents: totalCents,
                            paidByMemberId: paidByMemberId,
                            currentUserMemberId: trip.identityMemberId,
                            splits: splits
                        )
                        impactPill(impact: impact)
                    }

                    // Payer & Split tiles
                    HStack(spacing: 10) {
                        Button { activeSheet = .payer } label: {
                            HStack(spacing: 10) {
                                if let payerMember {
                                    MemberAvatar(
                                        initials: payerMember.initials,
                                        colorTheme: payerMember.avatarColorKey,
                                        size: 30,
                                        avatarPhotoPath: payerMember.avatarPhotoPath
                                    )
                                }
                                VStack(alignment: .leading, spacing: 2) {
                                    Text("Paid by")
                                        .font(.system(size: 11, weight: .semibold))
                                        .foregroundStyle(c.muted)
                                    Text(payerName)
                                        .font(.system(size: 15, weight: .bold))
                                        .foregroundStyle(c.ink)
                                        .lineLimit(1)
                                }
                                Spacer(minLength: 0)
                            }
                            .frame(maxWidth: .infinity, alignment: .leading)
                            .padding(14)
                            .background(c.card)
                            .clipShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
                            .overlay(RoundedRectangle(cornerRadius: 16, style: .continuous).stroke(c.line, lineWidth: 1))
                        }
                        .buttonStyle(.plain)

                        let splitHasError: Bool = {
                            if case .error = computedSplits { return true }
                            return false
                        }()

                        Button { activeSheet = .split } label: {
                            VStack(alignment: .leading, spacing: 2) {
                                Text(splitHasError
                                     ? "Check split"
                                     : ExpenseComposerHelper.formatSplitTileTitle(splitType: splitType, includedCount: includedCount))
                                    .font(.system(size: 11, weight: .semibold))
                                    .foregroundStyle(splitHasError ? c.debt : c.primary)
                                Text(ExpenseComposerHelper.formatSplitTileSubtitle(
                                    splitType: splitType,
                                    totalCents: totalCents,
                                    includedCount: includedCount,
                                    totalMembers: trip.members.count,
                                    currency: selectedCurrency
                                ))
                                .font(.system(size: 14, weight: .bold))
                                .foregroundStyle(c.ink)
                                .lineLimit(1)
                            }
                            .frame(maxWidth: .infinity, alignment: .leading)
                            .padding(14)
                            .background(c.card)
                            .clipShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
                            .overlay(
                                RoundedRectangle(cornerRadius: 16, style: .continuous)
                                    .stroke(splitHasError ? c.debt : c.line, lineWidth: splitHasError ? 1.5 : 1)
                            )
                        }
                        .buttonStyle(.plain)
                    }

                    // Date, Receipt, Note chips
                    HStack(spacing: 8) {
                        let epochMs = Int64(selectedDate.timeIntervalSince1970 * 1000.0)
                        SoftPillBadge(
                            text: ExpenseComposerHelper.formatExpenseDateChip(epochMs: epochMs),
                            containerColor: c.card,
                            contentColor: c.ink
                        ) {
                            showDatePicker = true
                        }
                        SoftPillBadge(
                            text: receiptPhotoPath == nil ? "Add receipt" : "Receipt ✓",
                            containerColor: receiptPhotoPath == nil ? c.card : c.mint,
                            contentColor: receiptPhotoPath == nil ? c.ink : c.primary
                        ) {
                            activeSheet = .receipt
                        }
                        SoftPillBadge(
                            text: trimmedNotes.isEmpty ? "Add note" : "Note ✓",
                            containerColor: trimmedNotes.isEmpty ? c.card : c.mint,
                            contentColor: trimmedNotes.isEmpty ? c.ink : c.primary
                        ) {
                            activeSheet = .note
                        }
                    }

                    if !trimmedNotes.isEmpty {
                        Button { activeSheet = .note } label: {
                            HStack(spacing: 10) {
                                Image(systemName: "note.text")
                                    .font(.system(size: 14))
                                    .foregroundStyle(c.primary)
                                Text(trimmedNotes)
                                    .font(.system(size: 13))
                                    .foregroundStyle(c.ink)
                                    .lineLimit(1)
                                Spacer()
                                Text("Edit")
                                    .font(.system(size: 12, weight: .bold))
                                    .foregroundStyle(c.primary)
                            }
                            .padding(.horizontal, 14)
                            .padding(.vertical, 10)
                            .background(c.card)
                            .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
                            .overlay(RoundedRectangle(cornerRadius: 14, style: .continuous).stroke(c.line, lineWidth: 1))
                        }
                        .buttonStyle(.plain)
                    }

                    if let receiptPhotoPath, let uiImage = UIImage(contentsOfFile: receiptPhotoPath) {
                        HStack(spacing: 12) {
                            Button { showReceiptLightbox = true } label: {
                                HStack(spacing: 12) {
                                    Image(uiImage: uiImage)
                                        .resizable()
                                        .scaledToFill()
                                        .frame(width: 54, height: 54)
                                        .clipShape(RoundedRectangle(cornerRadius: 10, style: .continuous))
                                    VStack(alignment: .leading, spacing: 2) {
                                        Text("Receipt attached")
                                            .font(.system(size: 14, weight: .semibold))
                                            .foregroundStyle(c.ink)
                                        Text("Tap to view")
                                            .font(.system(size: 12))
                                            .foregroundStyle(c.muted)
                                    }
                                }
                            }
                            .buttonStyle(.plain)

                            Spacer()

                            SoftPillBadge(text: "Change", containerColor: c.mint, contentColor: c.primary) {
                                activeSheet = .receipt
                            }
                            SoftPillBadge(text: "Remove", containerColor: c.coralBg, contentColor: c.debt) {
                                removeAttachedReceipt()
                            }
                        }
                        .padding(12)
                        .background(c.card)
                        .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
                        .overlay(RoundedRectangle(cornerRadius: 14, style: .continuous).stroke(c.line, lineWidth: 1))
                    }

                    if let displayedError = errorMessage ?? liveAmountWarning {
                        Text(displayedError)
                            .font(.system(size: 13, weight: .semibold))
                            .foregroundStyle(c.debt)
                    }
                }
                .padding(20)
            }
            .background(c.bg.ignoresSafeArea())
            .toolbarBackground(c.bg, for: .navigationBar)
            .navigationTitle(editingExpense == nil ? "Add expense" : "Edit expense")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .principal) {
                    VStack(spacing: 1) {
                        Text(editingExpense == nil ? "Add expense" : "Edit expense")
                            .font(.system(size: 16, weight: .bold))
                            .foregroundStyle(c.ink)
                        Text("\(trip.name) · \(selectedCurrency.code)")
                            .font(.system(size: 11, weight: .medium))
                            .foregroundStyle(c.muted)
                    }
                }
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel") {
                        if receiptPhotoPath != initialReceiptPath {
                            PhotoStorageService.deletePhotoIfInternal(receiptPhotoPath)
                        }
                        onDismiss()
                    }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Save") { attemptSave() }
                        .fontWeight(.bold)
                }
            }
            .sheet(item: $activeSheet) { sheet in
                switch sheet {
                case .category:
                    categoryPickerSheet
                case .payer:
                    payerPickerSheet
                case .split:
                    splitEditorSheet
                case .receipt:
                    receiptSheet
                case .note:
                    noteSheet
                }
            }
            .sheet(isPresented: $showDatePicker) {
                NavigationStack {
                    VStack {
                        DatePicker("Expense date", selection: $selectedDate, displayedComponents: .date)
                            .datePickerStyle(.graphical)
                            .tint(c.primary)
                            .padding()
                        Spacer()
                    }
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
                    .background(c.card.ignoresSafeArea())
                    .navigationTitle("Select date")
                    .navigationBarTitleDisplayMode(.inline)
                    .toolbar {
                        ToolbarItem(placement: .confirmationAction) {
                            Button("Done") { showDatePicker = false }
                        }
                    }
                }
                .presentationDetents([.medium])
                .presentationDragIndicator(.visible)
                .presentationBackground(c.card)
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
            .fullScreenCover(isPresented: $showCamera) {
                CameraPickerView { image in
                    showCamera = false
                    if let image {
                        pendingCropImage = image
                    }
                }
            }
            .sheet(item: Binding(
                get: { pendingCropImage.map { IdentifiableImage(image: $0) } },
                set: { if $0 == nil { pendingCropImage = nil } }
            )) { item in
                ReceiptCropSheet(
                    sourceImage: item.image,
                    filePrefix: "receipt",
                    onDismiss: { pendingCropImage = nil },
                    onPhotoSaved: { savedPath in
                        if receiptPhotoPath != initialReceiptPath {
                            PhotoStorageService.deletePhotoIfInternal(receiptPhotoPath)
                        }
                        receiptPhotoPath = savedPath
                        pendingCropImage = nil
                    }
                )
            }
            .fullScreenCover(isPresented: $showReceiptLightbox) {
                if let receiptPhotoPath {
                    ReceiptLightboxView(imagePath: receiptPhotoPath, title: descriptionText.isEmpty ? "Receipt" : descriptionText) {
                        showReceiptLightbox = false
                    }
                }
            }
        }
    }

    @ViewBuilder
    private func impactPill(impact: ExpenseBalanceImpact) -> some View {
        let (text, bg, fg): (String, Color, Color) = switch impact {
        case .lend(let cents):
            ("You lent \(CurrencyFormatter.format(cents, currency: selectedCurrency))", c.mint, c.primary)
        case .owe(let cents):
            ("You owe \(CurrencyFormatter.format(cents, currency: selectedCurrency))", c.coralBg, c.debt)
        case .allYours:
            ("Paid by you · Personal expense", c.card, c.muted)
        case .notInvolved:
            ("You're not involved in this split", c.card, c.muted)
        }
        Text(text)
            .font(.system(size: 13, weight: .bold))
            .foregroundStyle(fg)
            .padding(.horizontal, 14)
            .padding(.vertical, 8)
            .background(bg)
            .clipShape(Capsule())
    }

    private func removeAttachedReceipt() {
        if receiptPhotoPath != initialReceiptPath {
            PhotoStorageService.deletePhotoIfInternal(receiptPhotoPath)
        }
        receiptPhotoPath = nil
    }

    private func attemptSave() {
        let trimmedDesc = descriptionText.trimmingCharacters(in: .whitespacesAndNewlines)
        let descMissing = trimmedDesc.isEmpty
        let validCents = totalCents.flatMap { $0 > 0 ? $0 : nil }
        let amountInvalid = validCents == nil
        if descMissing || amountInvalid {
            isDescriptionError = descMissing
            isAmountError = amountInvalid
            if descMissing {
                errorMessage = "Enter a description."
            } else if case .invalid(let msg) = amountValidation {
                errorMessage = msg
            } else {
                errorMessage = "Enter an amount greater than zero."
            }
            return
        }
        guard let cents = validCents else { return }
        guard let splitRes = computedSplits else {
            errorMessage = "Invalid split configuration."
            activeSheet = .split
            return
        }
        switch splitRes {
        case .error(let msg):
            errorMessage = msg
            activeSheet = .split
        case .success(let splits):
            if initialReceiptPath != receiptPhotoPath {
                PhotoStorageService.deletePhotoIfInternal(initialReceiptPath)
            }
            let epochMs = Int64(selectedDate.timeIntervalSince1970 * 1000.0)
            onSave(
                editingExpense?.id,
                trip.id,
                trimmedDesc,
                cents,
                paidByMemberId,
                splitType,
                categoryIcon,
                splits,
                notes.trimmingCharacters(in: .whitespacesAndNewlines),
                receiptPhotoPath,
                epochMs,
                selectedCurrency
            )
        }
    }

    private var categoryPickerSheet: some View {
        NavigationStack {
            ScrollView {
                LazyVGrid(columns: [GridItem(.adaptive(minimum: 96), spacing: 10)], spacing: 10) {
                    ForEach(ExpenseComposerHelper.expenseCategoryOptions) { opt in
                        let selected = categoryIcon == opt.icon
                        Button {
                            categoryIcon = opt.icon
                            categoryPinned = true
                            activeSheet = nil
                        } label: {
                            VStack(spacing: 8) {
                                CategoryTile(iconKey: opt.icon, colorTheme: .mint, size: 42, cornerRadius: 12, iconSize: 18)
                                Text(opt.label)
                                    .font(.system(size: 13, weight: .semibold))
                                    .foregroundStyle(selected ? c.primary : c.ink)
                                    .lineLimit(1)
                            }
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 12)
                            .padding(.horizontal, 8)
                            .background(selected ? c.mint : c.bg)
                            .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
                            .overlay(
                                RoundedRectangle(cornerRadius: 14, style: .continuous)
                                    .stroke(selected ? c.primary : c.line, lineWidth: 1)
                            )
                        }
                        .buttonStyle(.plain)
                    }
                }
                .padding(20)
            }
            .background(c.card.ignoresSafeArea())
            .navigationTitle("Category")
            .navigationBarTitleDisplayMode(.inline)
        }
        .presentationDetents([.medium, .large])
        .presentationDragIndicator(.visible)
        .presentationBackground(c.card)
    }

    private var payerPickerSheet: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 10) {
                    ForEach(trip.members) { member in
                        Button {
                            paidByMemberId = member.id
                            activeSheet = nil
                        } label: {
                            HStack(spacing: 12) {
                                MemberAvatar(initials: member.initials, colorTheme: member.avatarColorKey, size: 36, avatarPhotoPath: member.avatarPhotoPath)
                                Text(member.id == trip.identityMemberId ? ProfileHelper.formatCurrentUserLabel(member.firstName) : member.name)
                                    .font(.system(size: 15, weight: .semibold))
                                    .foregroundStyle(c.ink)
                                Spacer()
                                if paidByMemberId == member.id {
                                    Image(systemName: "checkmark").foregroundStyle(c.primary)
                                }
                            }
                            .padding(12)
                            .background(paidByMemberId == member.id ? c.mint : c.bg)
                            .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
                            .overlay(
                                RoundedRectangle(cornerRadius: 14, style: .continuous)
                                    .stroke(paidByMemberId == member.id ? c.primary : c.line, lineWidth: 1)
                            )
                        }
                        .buttonStyle(.plain)
                    }
                }
                .padding(20)
            }
            .background(c.card.ignoresSafeArea())
            .navigationTitle("Who paid?")
            .navigationBarTitleDisplayMode(.inline)
        }
        .presentationDetents([.medium])
        .presentationDragIndicator(.visible)
        .presentationBackground(c.card)
    }

    private var splitEditorSheet: some View {
        let splitHasError: Bool = {
            if case .error = computedSplits { return true }
            return false
        }()
        let liveSharesByMember: [Int64: Int64] = {
            if case let .success(splits) = computedSplits {
                return splits
            }
            return [:]
        }()
        let exactPlaceholder = trip.currency.decimalDigits == 0 ? "0" : "0.00"

        return NavigationStack {
            VStack(spacing: 14) {
                Text(
                    (totalCents ?? 0) > 0
                    ? "Total \(CurrencyFormatter.format(totalCents ?? 0, currency: trip.currency))"
                    : "Enter an amount above to preview each share"
                )
                .font(.system(size: 13, weight: .semibold))
                .foregroundStyle(c.muted)

                Picker("Split type", selection: $splitType) {
                    ForEach(SplitType.allCases, id: \.rawValue) { mode in
                        Text(mode.label).tag(mode)
                    }
                }
                .pickerStyle(.segmented)
                .padding(.horizontal, 16)

                ScrollView {
                    VStack(spacing: 8) {
                        ForEach(trip.members) { member in
                            let shareCents = liveSharesByMember[member.id]
                            HStack(spacing: 12) {
                                MemberAvatar(initials: member.initials, colorTheme: member.avatarColorKey, size: 34, avatarPhotoPath: member.avatarPhotoPath)
                                VStack(alignment: .leading, spacing: 1) {
                                    Text(member.id == trip.identityMemberId ? "You" : member.name)
                                        .font(.system(size: 15, weight: .medium))
                                        .foregroundStyle(c.ink)
                                    if splitType != .exact, let shareCents, shareCents > 0 {
                                        Text(CurrencyFormatter.format(shareCents, currency: trip.currency))
                                            .font(.system(size: 12, weight: .semibold))
                                            .foregroundStyle(c.primary)
                                    }
                                }
                                Spacer()

                                switch splitType {
                                case .equal:
                                    Toggle("", isOn: Binding(
                                        get: { equalIncluded[member.id] ?? true },
                                        set: { equalIncluded[member.id] = $0 }
                                    ))
                                    .labelsHidden()
                                    .tint(c.primary)
                                case .exact:
                                    TextField(exactPlaceholder, text: Binding(
                                        get: { exactInputs[member.id] ?? "" },
                                        set: { exactInputs[member.id] = $0 }
                                    ))
                                    .keyboardType(.decimalPad)
                                    .multilineTextAlignment(.trailing)
                                    .foregroundStyle(c.ink)
                                    .frame(width: 90)
                                    .padding(8)
                                    .background(c.bg)
                                    .clipShape(RoundedRectangle(cornerRadius: 8))
                                    .overlay(
                                        RoundedRectangle(cornerRadius: 8)
                                            .stroke(splitHasError ? c.debt : c.line, lineWidth: splitHasError ? 1.5 : 1)
                                    )
                                case .percent:
                                    HStack(spacing: 4) {
                                        TextField("0", text: Binding(
                                            get: { percentInputs[member.id] ?? "" },
                                            set: { percentInputs[member.id] = $0 }
                                        ))
                                        .keyboardType(.decimalPad)
                                        .multilineTextAlignment(.trailing)
                                        .foregroundStyle(c.ink)
                                        .frame(width: 64)
                                        .padding(8)
                                        .background(c.bg)
                                        .clipShape(RoundedRectangle(cornerRadius: 8))
                                        .overlay(
                                            RoundedRectangle(cornerRadius: 8)
                                                .stroke(splitHasError ? c.debt : c.line, lineWidth: splitHasError ? 1.5 : 1)
                                        )
                                        Text("%").foregroundStyle(c.muted)
                                    }
                                case .shares:
                                    let count = shareInputs[member.id] ?? 1
                                    Stepper("\(count)x", value: Binding(
                                        get: { shareInputs[member.id] ?? 1 },
                                        set: { shareInputs[member.id] = max(0, $0) }
                                    ), in: 0...99)
                                    .fixedSize()
                                }
                            }
                            .padding(.horizontal, 16)
                            .padding(.vertical, 8)
                            .contentShape(Rectangle())
                            .onTapGesture {
                                if splitType == .equal {
                                    equalIncluded[member.id] = !(equalIncluded[member.id] ?? true)
                                }
                            }
                        }
                    }
                }

                if case let .error(msg) = computedSplits {
                    Text(msg)
                        .font(.system(size: 12, weight: .semibold))
                        .foregroundStyle(c.debt)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .padding(.horizontal, 16)
                }

                OxtopusButton(title: "Done") {
                    activeSheet = nil
                }
                .padding(.horizontal, 16)
                .padding(.bottom, 12)
            }
            .background(c.card.ignoresSafeArea())
            .navigationTitle("Split options")
            .navigationBarTitleDisplayMode(.inline)
        }
        .presentationDetents([.medium, .large])
        .presentationDragIndicator(.visible)
        .presentationBackground(c.card)
    }

    private var receiptSheet: some View {
        NavigationStack {
            VStack(spacing: 12) {
                Text("Attach a receipt photo for this expense.")
                    .font(.system(size: 13))
                    .foregroundStyle(c.muted)
                    .frame(maxWidth: .infinity, alignment: .leading)

                OxtopusButton(title: "Choose from library", iconSystemName: "photo") {
                    activeSheet = nil
                    showPhotoPicker = true
                }
                OxtopusButton(title: "Take photo", iconSystemName: "camera", isSecondary: true) {
                    activeSheet = nil
                    showCamera = true
                }
                if receiptPhotoPath != nil {
                    OxtopusButton(title: "View full receipt", iconSystemName: "arrow.up.left.and.arrow.down.right", isSecondary: true) {
                        activeSheet = nil
                        showReceiptLightbox = true
                    }
                    OxtopusButton(title: "Remove receipt", iconSystemName: "trash", isSecondary: true) {
                        removeAttachedReceipt()
                        activeSheet = nil
                    }
                }
                Spacer()
            }
            .padding(20)
            .background(c.card.ignoresSafeArea())
            .navigationTitle("Receipt photo")
            .navigationBarTitleDisplayMode(.inline)
        }
        .presentationDetents([.medium])
        .presentationDragIndicator(.visible)
        .presentationBackground(c.card)
    }

    private var noteSheet: some View {
        NavigationStack {
            VStack(spacing: 14) {
                ZStack(alignment: .topLeading) {
                    TextEditor(text: $notes)
                        .scrollContentBackground(.hidden)
                        .font(.system(size: 15))
                        .foregroundStyle(c.ink)
                        .frame(minHeight: 120)
                        .padding(8)
                    if notes.isEmpty {
                        Text("Add a note...")
                            .font(.system(size: 15))
                            .foregroundStyle(c.muted.opacity(0.65))
                            .padding(.horizontal, 13)
                            .padding(.vertical, 16)
                            .allowsHitTesting(false)
                    }
                }
                .background(c.bg)
                .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
                .overlay(
                    RoundedRectangle(cornerRadius: 14, style: .continuous)
                        .stroke(c.line, lineWidth: 1)
                )

                HStack(spacing: 12) {
                    if !notes.isEmpty {
                        OxtopusButton(title: "Clear", isSecondary: true) {
                            notes = ""
                        }
                    }
                    OxtopusButton(title: "Done") {
                        activeSheet = nil
                    }
                }
                Spacer()
            }
            .padding(20)
            .background(c.card.ignoresSafeArea())
            .navigationTitle("Note")
            .navigationBarTitleDisplayMode(.inline)
        }
        .presentationDetents([.medium])
        .presentationDragIndicator(.visible)
        .presentationBackground(c.card)
    }
}
