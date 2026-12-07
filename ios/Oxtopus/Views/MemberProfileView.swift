import OxtopusCore
import PhotosUI
import SwiftUI

struct MemberProfileView: View {
    @Environment(\.oxtopusColors) private var c
    let member: Member
    let isSelf: Bool
    let userEmail: String
    let contextTripDetail: GroupDetailUiModel?
    let allTrips: [GroupSummary]
    let onDismiss: () -> Void
    let onOpenTrip: (Int64) -> Void
    var onSettleWithMember: ((Int64, SuggestedTransfer) -> Void)? = nil
    var onSaveSelfPhoto: ((String) -> Void)? = nil
    var onRemoveSelfPhoto: (() -> Void)? = nil
    var onSaveSelfProfile: ((String, String) -> Void)? = nil
    var onRemoveFromTrip: (() -> Void)? = nil

    @State private var nameInput: String
    @State private var emailInput: String
    @State private var errorText: String?
    @State private var isNameError = false
    @State private var isEmailError = false

    @State private var selectedPhotoItem: PhotosPickerItem?
    @State private var showPhotoPicker = false
    @State private var showPhotoOptions = false
    @State private var showFullPhoto = false
    @State private var showRemovePhotoConfirm = false
    @State private var showRemoveMemberConfirm = false
    @State private var removalBlockedReason: String?
    @State private var pendingCropImage: UIImage?

    init(
        member: Member,
        isSelf: Bool,
        userEmail: String,
        contextTripDetail: GroupDetailUiModel?,
        allTrips: [GroupSummary],
        onDismiss: @escaping () -> Void,
        onOpenTrip: @escaping (Int64) -> Void,
        onSettleWithMember: ((Int64, SuggestedTransfer) -> Void)? = nil,
        onSaveSelfPhoto: ((String) -> Void)? = nil,
        onRemoveSelfPhoto: (() -> Void)? = nil,
        onSaveSelfProfile: ((String, String) -> Void)? = nil,
        onRemoveFromTrip: (() -> Void)? = nil
    ) {
        self.member = member
        self.isSelf = isSelf
        self.userEmail = userEmail
        self.contextTripDetail = contextTripDetail
        self.allTrips = allTrips
        self.onDismiss = onDismiss
        self.onOpenTrip = onOpenTrip
        self.onSettleWithMember = onSettleWithMember
        self.onSaveSelfPhoto = onSaveSelfPhoto
        self.onRemoveSelfPhoto = onRemoveSelfPhoto
        self.onSaveSelfProfile = onSaveSelfProfile
        self.onRemoveFromTrip = onRemoveFromTrip
        _nameInput = State(initialValue: member.name)
        _emailInput = State(initialValue: userEmail)
    }

    var body: some View {
        let memberTrips = ProfileHelper.tripsForProfile(
            allTrips: allTrips,
            memberId: member.id,
            isSelf: isSelf
        )
        let selfStats = isSelf ? ProfileHelper.computeSelfStats(trips: memberTrips) : nil
        let canSave = !nameInput.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty

        ScrollView {
            VStack(spacing: 16) {
                // Mint header band + overlapping avatar
                ZStack(alignment: .bottom) {
                    VStack(spacing: 0) {
                        HStack {
                            Button(action: onDismiss) {
                                Image(systemName: "chevron.left")
                                    .font(.system(size: 16, weight: .bold))
                                    .foregroundStyle(c.ink)
                                    .frame(width: 38, height: 38)
                                    .background(c.card)
                                    .clipShape(Circle())
                                    .overlay(Circle().stroke(c.mintBorder, lineWidth: 1))
                            }
                            .buttonStyle(.plain)

                            Spacer()

                            Text(isSelf ? "Profile" : "Member")
                                .font(.system(size: 16, weight: .bold))
                                .foregroundStyle(c.ink)

                            Spacer()

                            if isSelf && onSaveSelfProfile != nil {
                                Button {
                                    attemptSave()
                                } label: {
                                    Text("Save")
                                        .font(.system(size: 13, weight: .bold))
                                        .foregroundStyle(canSave ? c.onPrimary : c.muted)
                                        .padding(.horizontal, 16)
                                        .padding(.vertical, 8)
                                        .background(canSave ? c.primary : c.card)
                                        .clipShape(Capsule())
                                        .overlay(Capsule().stroke(canSave ? Color.clear : c.mintBorder, lineWidth: 1))
                                }
                                .buttonStyle(.plain)
                            } else {
                                Color.clear.frame(width: 38, height: 38)
                            }
                        }
                        .padding(.horizontal, 18)
                        .padding(.top, 14)

                        Spacer().frame(height: 52)
                        Divider().overlay(c.mintBorder)
                    }
                    .background(c.mint)
                    .padding(.bottom, 44)

                    ZStack(alignment: .bottomTrailing) {
                        Button {
                            if isSelf {
                                if member.avatarPhotoPath == nil {
                                    showPhotoPicker = true
                                } else {
                                    showPhotoOptions = true
                                }
                            } else if member.avatarPhotoPath != nil {
                                showFullPhoto = true
                            }
                        } label: {
                            MemberAvatar(
                                initials: member.initials,
                                colorTheme: member.avatarColorKey,
                                size: 84,
                                avatarPhotoPath: member.avatarPhotoPath
                            )
                            .overlay(Circle().stroke(c.bg, lineWidth: 3))
                        }
                        .buttonStyle(.plain)

                        if isSelf && onSaveSelfPhoto != nil {
                            Button {
                                if member.avatarPhotoPath == nil {
                                    showPhotoPicker = true
                                } else {
                                    showPhotoOptions = true
                                }
                            } label: {
                                Image(systemName: "camera.fill")
                                    .font(.system(size: 12, weight: .bold))
                                    .foregroundStyle(c.onPrimary)
                                    .frame(width: 28, height: 28)
                                    .background(c.primary)
                                    .clipShape(Circle())
                                    .overlay(Circle().stroke(c.bg, lineWidth: 2))
                            }
                            .buttonStyle(.plain)
                        }
                    }
                }

                VStack(spacing: 16) {
                    VStack(spacing: 3) {
                        let trimmedName = nameInput.trimmingCharacters(in: .whitespacesAndNewlines)
                        let trimmedEmail = emailInput.trimmingCharacters(in: .whitespacesAndNewlines)
                        Text(isSelf ? (trimmedName.isEmpty ? member.name : trimmedName) : member.name)
                            .font(.system(size: 20, weight: .heavy))
                            .foregroundStyle(c.ink)
                        Text(isSelf
                            ? (trimmedEmail.isEmpty ? "No email added yet" : trimmedEmail)
                            : (contextTripDetail.map { "In \($0.summary.name)" } ?? "Trip member"))
                            .font(.system(size: 13))
                            .foregroundStyle(c.muted)
                    }

                    if isSelf, let stats = selfStats {
                        HStack(spacing: 10) {
                            statTile(value: "\(stats.tripCount)", label: stats.tripCount == 1 ? "Trip" : "Trips", color: c.ink)
                            statTile(value: stats.paidValue, label: stats.paidLabel, color: c.ink)
                            statTile(
                                value: stats.netValue,
                                label: stats.netLabel,
                                color: stats.netSign > 0 ? c.primary : (stats.netSign < 0 ? c.debt : c.muted)
                            )
                        }
                    } else if !isSelf, let detail = contextTripDetail,
                              detail.summary.members.contains(where: { $0.id == member.id }) {
                        friendStatsSection(detail: detail)
                    }

                    if isSelf && onSaveSelfProfile != nil {
                        VStack(alignment: .leading, spacing: 6) {
                            CardListContainer(cornerRadius: 20) {
                                VStack(alignment: .leading, spacing: 4) {
                                    Text("NAME")
                                        .font(.system(size: 10, weight: .semibold))
                                        .tracking(0.6)
                                        .foregroundStyle(isNameError ? c.debt : c.muted)
                                    TextField("Your name", text: $nameInput)
                                        .textInputAutocapitalization(.words)
                                        .font(.system(size: 15, weight: .bold))
                                        .foregroundStyle(c.ink)
                                        .onChange(of: nameInput) { _, _ in
                                            isNameError = false
                                            errorText = nil
                                        }
                                }
                                .frame(maxWidth: .infinity, alignment: .leading)
                                .padding(.horizontal, 16)
                                .padding(.vertical, 13)
                                .background(isNameError ? c.coralBg.opacity(0.45) : Color.clear)

                                Divider().overlay(c.line)

                                VStack(alignment: .leading, spacing: 4) {
                                    Text("EMAIL (OPTIONAL)")
                                        .font(.system(size: 10, weight: .semibold))
                                        .tracking(0.6)
                                        .foregroundStyle(isEmailError ? c.debt : c.muted)
                                    TextField("Add email for expense updates", text: $emailInput)
                                        .keyboardType(.emailAddress)
                                        .textInputAutocapitalization(.never)
                                        .autocorrectionDisabled()
                                        .font(.system(size: 14, weight: .semibold))
                                        .foregroundStyle(c.ink)
                                        .onChange(of: emailInput) { _, _ in
                                            isEmailError = false
                                            errorText = nil
                                        }
                                }
                                .frame(maxWidth: .infinity, alignment: .leading)
                                .padding(.horizontal, 16)
                                .padding(.vertical, 13)
                                .background(isEmailError ? c.coralBg.opacity(0.45) : Color.clear)
                            }
                            .overlay(
                                RoundedRectangle(cornerRadius: 20, style: .continuous)
                                    .stroke((isNameError || isEmailError) ? c.debt : Color.clear, lineWidth: 1.5)
                            )

                            if let errorText {
                                Text(errorText)
                                    .font(.system(size: 12, weight: .semibold))
                                    .foregroundStyle(c.debt)
                            }

                            Text("Optional · Used for expense, settlement, and trip email alerts.")
                                .font(.system(size: 12))
                                .foregroundStyle(c.muted)
                        }
                    }

                    VStack(alignment: .leading, spacing: 8) {
                        Text(isSelf ? "Your trips (\(memberTrips.count))" : "Shared trips (\(memberTrips.count))")
                            .font(.system(size: 13, weight: .semibold))
                            .foregroundStyle(c.muted)

                        CardListContainer(cornerRadius: 20) {
                            if memberTrips.isEmpty {
                                Text("No trips yet.")
                                    .font(.system(size: 14))
                                    .foregroundStyle(c.muted)
                                    .padding(16)
                                    .frame(maxWidth: .infinity, alignment: .leading)
                            } else {
                                ForEach(Array(memberTrips.enumerated()), id: \.element.id) { idx, trip in
                                    if idx > 0 { Divider().overlay(c.line) }
                                    Button {
                                        onOpenTrip(trip.id)
                                    } label: {
                                        HStack(spacing: 12) {
                                            CategoryTile(
                                                iconKey: trip.icon,
                                                colorTheme: trip.colorTheme,
                                                size: 38,
                                                cornerRadius: 11,
                                                iconSize: 16,
                                                customPhotoPath: trip.customPhotoPath
                                            )
                                            VStack(alignment: .leading, spacing: 2) {
                                                Text(trip.name)
                                                    .font(.system(size: 14, weight: .bold))
                                                    .foregroundStyle(c.ink)
                                                    .lineLimit(1)
                                                Text("\(trip.currency.code) · \(trip.isSettled ? "Settled" : "Open")")
                                                    .font(.system(size: 12))
                                                    .foregroundStyle(c.muted)
                                            }
                                            Spacer()
                                            if isSelf {
                                                let text: String = {
                                                    if trip.isSettled { return "Settled" }
                                                    if trip.currentUserBalanceCents == 0 { return "Even" }
                                                    return CurrencyFormatter.formatSigned(trip.currentUserBalanceCents, currency: trip.currency)
                                                }()
                                                let color: Color = {
                                                    if trip.isSettled || trip.currentUserBalanceCents == 0 { return c.muted }
                                                    return trip.currentUserBalanceCents < 0 ? c.debt : c.primary
                                                }()
                                                Text(text)
                                                    .font(.system(size: 13, weight: .bold))
                                                    .foregroundStyle(color)
                                            }
                                        }
                                        .padding(14)
                                    }
                                    .buttonStyle(.plain)
                                }
                            }
                        }
                    }

                    if !isSelf, let detail = contextTripDetail, let onRemoveFromTrip {
                        Button {
                            switch TripAdminRules.checkCanRemoveMember(member: member, detail: detail) {
                            case .allowed: showRemoveMemberConfirm = true
                            case .blocked(let reason): removalBlockedReason = reason
                            }
                        } label: {
                            HStack(spacing: 8) {
                                Image(systemName: "trash")
                                    .font(.system(size: 15, weight: .bold))
                                Text("Remove from trip")
                                    .font(.system(size: 14, weight: .bold))
                            }
                            .foregroundStyle(c.debt)
                            .frame(maxWidth: .infinity)
                            .frame(height: 48)
                            .background(c.card)
                            .clipShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
                            .overlay(RoundedRectangle(cornerRadius: 16, style: .continuous).stroke(c.line, lineWidth: 1))
                        }
                        .buttonStyle(.plain)
                    }
                }
                .padding(.horizontal, 20)
                .padding(.bottom, 28)
            }
        }
        .background(c.bg.ignoresSafeArea())
        .confirmationDialog("Profile photo", isPresented: $showPhotoOptions, titleVisibility: .visible) {
            Button("Change photo") { showPhotoPicker = true }
            if member.avatarPhotoPath != nil {
                Button("View full photo") { showFullPhoto = true }
                Button("Remove photo", role: .destructive) { showRemovePhotoConfirm = true }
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
                shape: .circle,
                previewTitle: nameInput.isEmpty ? member.name : nameInput,
                filePrefix: "profile",
                onDismiss: { pendingCropImage = nil },
                onPhotoSaved: { savedPath in
                    onSaveSelfPhoto?(savedPath)
                    pendingCropImage = nil
                }
            )
        }
        .fullScreenCover(isPresented: $showFullPhoto) {
            if let path = member.avatarPhotoPath {
                ReceiptLightboxView(imagePath: path, title: member.name) {
                    showFullPhoto = false
                }
            }
        }
        .alert("Remove profile photo?", isPresented: $showRemovePhotoConfirm) {
            Button("Remove", role: .destructive) { onRemoveSelfPhoto?() }
            Button("Cancel", role: .cancel) {}
        }
        .alert("Remove \(member.firstName)?", isPresented: $showRemoveMemberConfirm) {
            Button("Remove", role: .destructive) { onRemoveFromTrip?() }
            Button("Cancel", role: .cancel) {}
        } message: {
            Text("Remove \(member.name) from \"\(contextTripDetail?.summary.name ?? "this trip")\"?")
        }
        .alert("Cannot remove \(member.firstName)", isPresented: Binding(
            get: { removalBlockedReason != nil },
            set: { if !$0 { removalBlockedReason = nil } }
        )) {
            Button("OK", role: .cancel) {}
        } message: {
            Text(removalBlockedReason ?? "")
        }
    }

    private func attemptSave() {
        let trimmedName = nameInput.trimmingCharacters(in: .whitespacesAndNewlines)
        let trimmedEmail = emailInput.trimmingCharacters(in: .whitespacesAndNewlines)
        if let nameErr = ProfileHelper.validateDisplayName(trimmedName) {
            isNameError = true
            isEmailError = false
            errorText = nameErr
            return
        }
        if let emailErr = ProfileHelper.validateOptionalEmail(trimmedEmail) {
            isEmailError = true
            isNameError = false
            errorText = emailErr
            return
        }
        onSaveSelfProfile?(trimmedName, trimmedEmail)
        onDismiss()
    }

    private func statTile(value: String, label: String, color: Color) -> some View {
        VStack(spacing: 2) {
            Text(value)
                .font(.system(size: 16, weight: .heavy))
                .foregroundStyle(color)
                .lineLimit(1)
            Text(label)
                .font(.system(size: 11, weight: .semibold))
                .foregroundStyle(c.muted)
        }
        .frame(maxWidth: .infinity)
        .padding(.vertical, 12)
        .background(c.card)
        .clipShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
        .overlay(RoundedRectangle(cornerRadius: 16, style: .continuous).stroke(c.line, lineWidth: 1))
    }

    @ViewBuilder
    private func friendStatsSection(detail: GroupDetailUiModel) -> some View {
        let trip = detail.summary
        let currency = trip.currency
        let memberBalance = detail.memberBalances[member.id] ?? 0
        let paidExpenses = detail.activities.filter { !$0.isSettlement && $0.paidByMemberId == member.id }
        let totalPaid = paidExpenses.reduce(Int64(0)) { $0 + $1.totalAmountCents }
        let matchingTransfer = detail.suggestedTransfers.first {
            ($0.fromMemberId == trip.identityMemberId && $0.toMemberId == member.id) ||
            ($0.toMemberId == trip.identityMemberId && $0.fromMemberId == member.id)
        }

        let (balText, balColor): (String, Color) = {
            if let t = matchingTransfer {
                let fmt = CurrencyFormatter.format(t.amountCents, currency: currency)
                return t.currentUserIsPayer ? ("You owe \(fmt)", c.debt) : ("Owes you \(fmt)", c.primary)
            }
            if memberBalance > 0 { return ("Gets back \(CurrencyFormatter.format(memberBalance, currency: currency))", c.primary) }
            if memberBalance < 0 { return ("Owes \(CurrencyFormatter.format(-memberBalance, currency: currency))", c.debt) }
            return ("Settled", c.muted)
        }()

        HStack(spacing: 10) {
            VStack(alignment: .leading, spacing: 3) {
                Text("BALANCE").font(.system(size: 10, weight: .semibold)).tracking(0.5).foregroundStyle(c.muted)
                Text(balText).font(.system(size: 15, weight: .heavy)).foregroundStyle(balColor).lineLimit(1)
            }
            .padding(14)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(c.card)
            .clipShape(RoundedRectangle(cornerRadius: 18, style: .continuous))
            .overlay(RoundedRectangle(cornerRadius: 18, style: .continuous).stroke(c.line, lineWidth: 1))

            VStack(alignment: .leading, spacing: 3) {
                Text("PAID").font(.system(size: 10, weight: .semibold)).tracking(0.5).foregroundStyle(c.muted)
                Text(CurrencyFormatter.format(totalPaid, currency: currency))
                    .font(.system(size: 15, weight: .heavy)).foregroundStyle(c.ink).lineLimit(1)
                Text("\(paidExpenses.count) \(paidExpenses.count == 1 ? "expense" : "expenses")")
                    .font(.system(size: 11)).foregroundStyle(c.muted)
            }
            .padding(14)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(c.card)
            .clipShape(RoundedRectangle(cornerRadius: 18, style: .continuous))
            .overlay(RoundedRectangle(cornerRadius: 18, style: .continuous).stroke(c.line, lineWidth: 1))
        }

        if let matchingTransfer, let onSettleWithMember {
            OxtopusButton(title: "Settle up with \(member.firstName)", iconSystemName: "arrow.left.arrow.right") {
                onSettleWithMember(trip.id, matchingTransfer)
            }
        }
    }
}
