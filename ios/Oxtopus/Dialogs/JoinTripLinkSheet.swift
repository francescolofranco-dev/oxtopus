import OxtopusCore
import SwiftUI
import UIKit

struct JoinTripLinkSheet: View {
    @Environment(\.oxtopusColors) private var c
    let initialPayload: SharedTripPayload?
    let defaultUserName: String
    let initialError: String?
    let findExistingGroupId: (String) -> Int64?
    let onOpenExistingTrip: (Int64) -> Void
    let onDismiss: () -> Void
    let onJoinTrip: (SharedTripPayload, String?, String?, GroupThemeColor) -> Void

    @State private var decodedPayload: SharedTripPayload?
    @State private var rawLinkInput = ""
    @State private var errorMessage: String?
    @State private var isLinkError: Bool
    @State private var isNameError = false
    @State private var newNameInput = ""
    @State private var showCancelConfirm = false
    @State private var isSubmitting = false

    private var existingGroupId: Int64? {
        decodedPayload.flatMap { findExistingGroupId($0.shareToken) }
    }

    private var configuredName: String? {
        let trimmed = defaultUserName.trimmingCharacters(in: .whitespacesAndNewlines)
        if !trimmed.isEmpty && trimmed.caseInsensitiveCompare("You") != .orderedSame {
            return trimmed
        }
        return nil
    }

    init(
        initialPayload: SharedTripPayload?,
        defaultUserName: String,
        initialError: String? = nil,
        findExistingGroupId: @escaping (String) -> Int64? = { _ in nil },
        onOpenExistingTrip: @escaping (Int64) -> Void = { _ in },
        onDismiss: @escaping () -> Void,
        onJoinTrip: @escaping (SharedTripPayload, String?, String?, GroupThemeColor) -> Void
    ) {
        self.initialPayload = initialPayload
        self.defaultUserName = defaultUserName
        self.initialError = initialError
        self.findExistingGroupId = findExistingGroupId
        self.onOpenExistingTrip = onOpenExistingTrip
        self.onDismiss = onDismiss
        self.onJoinTrip = onJoinTrip
        _decodedPayload = State(initialValue: initialPayload)
        _errorMessage = State(initialValue: initialError)
        _isLinkError = State(initialValue: initialError != nil && initialPayload == nil)
        let trimmed = defaultUserName.trimmingCharacters(in: .whitespacesAndNewlines)
        let prefill = (!trimmed.isEmpty && trimmed.caseInsensitiveCompare("You") != .orderedSame) ? trimmed : ""
        _newNameInput = State(initialValue: prefill)
    }

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 14) {
                    if let payload = decodedPayload {
                        let peopleLabel = payload.members.count == 1 ? "1 person" : "\(payload.members.count) people"
                        let expenseLabel = payload.expenses.count == 1 ? "1 expense" : "\(payload.expenses.count) expenses"

                        VStack(alignment: .leading, spacing: 10) {
                            HStack(spacing: 12) {
                                CategoryTile(
                                    iconKey: IconKey.fromName(payload.iconKey, default: .plane),
                                    colorTheme: GroupThemeColor.fromName(payload.colorKey, default: .sand),
                                    size: 44
                                )
                                VStack(alignment: .leading, spacing: 2) {
                                    Text(payload.groupName)
                                        .font(.system(size: 15, weight: .bold))
                                        .foregroundStyle(c.ink)
                                    if !payload.sharedByName.isEmpty {
                                        Text("Invited by \(payload.sharedByName)")
                                            .font(.system(size: 12))
                                            .foregroundStyle(c.muted)
                                    }
                                    Text("\(peopleLabel) · \(expenseLabel)")
                                        .font(.system(size: 12))
                                        .foregroundStyle(c.muted)
                                }
                                Spacer()
                            }

                            if !payload.members.isEmpty {
                                Text("Already in trip: \(payload.members.map(\.name).joined(separator: ", "))")
                                    .font(.system(size: 12))
                                    .foregroundStyle(c.muted)
                            }
                        }
                        .padding(14)
                        .background(c.mint)
                        .clipShape(RoundedRectangle(cornerRadius: 18, style: .continuous))
                        .overlay(
                            RoundedRectangle(cornerRadius: 18, style: .continuous)
                                .stroke(c.mintBorder, lineWidth: 1)
                        )

                        if let existingGroupId {
                            Text("You're already in this trip.")
                                .font(.system(size: 14, weight: .semibold))
                                .foregroundStyle(c.ink)
                                .frame(maxWidth: .infinity, alignment: .leading)
                                .padding(.horizontal, 14)
                                .padding(.vertical, 12)
                                .background(c.bg)
                                .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
                                .overlay(
                                    RoundedRectangle(cornerRadius: 14, style: .continuous)
                                        .stroke(c.line, lineWidth: 1)
                                )
                        } else if let configuredName {
                            let previewMember = Member(id: 0, name: configuredName, isCurrentUser: true)
                            HStack(spacing: 12) {
                                MemberAvatar(
                                    initials: previewMember.initials,
                                    colorTheme: .mint,
                                    size: 34
                                )
                                Text("You will join as \(configuredName)")
                                    .font(.system(size: 14, weight: .semibold))
                                    .foregroundStyle(c.ink)
                                Spacer()
                            }
                            .padding(.horizontal, 12)
                            .padding(.vertical, 10)
                            .background(c.bg)
                            .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
                            .overlay(
                                RoundedRectangle(cornerRadius: 14, style: .continuous)
                                    .stroke(c.line, lineWidth: 1)
                            )
                        } else {
                            TextField("Your name", text: $newNameInput)
                                .foregroundStyle(c.ink)
                                .textInputAutocapitalization(.words)
                                .padding(12)
                                .background(c.bg)
                                .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                                .overlay(
                                    RoundedRectangle(cornerRadius: 12, style: .continuous)
                                        .stroke(isNameError ? c.debt : c.line, lineWidth: isNameError ? 1.5 : 1)
                                )
                                .onChange(of: newNameInput) { _, _ in
                                    errorMessage = nil
                                    isNameError = false
                                }
                        }

                        if let errorMessage {
                            Text(errorMessage)
                                .font(.system(size: 12, weight: .semibold))
                                .foregroundStyle(c.debt)
                        }

                        if let existingGroupId {
                            HStack(spacing: 10) {
                                OxtopusButton(title: "Close", isSecondary: true, action: onDismiss)
                                OxtopusButton(title: "Open Trip") {
                                    onOpenExistingTrip(existingGroupId)
                                }
                            }
                        } else {
                            HStack(spacing: 10) {
                                OxtopusButton(title: "Cancel", isSecondary: true) {
                                    showCancelConfirm = true
                                }
                                OxtopusButton(title: "Join Trip") {
                                    guard !isSubmitting else { return }
                                    let joinName = (configuredName ?? newNameInput).trimmingCharacters(in: .whitespacesAndNewlines)
                                    if let nameErr = ProfileHelper.validateDisplayName(joinName) {
                                        errorMessage = nameErr
                                        isNameError = true
                                        return
                                    }
                                    isSubmitting = true
                                    onJoinTrip(payload, nil, joinName, .mint)
                                }
                            }
                        }
                    } else {
                        Text("Paste an Oxtopus invite link sent by a friend.")
                            .font(.system(size: 13))
                            .foregroundStyle(c.muted)

                        ZStack(alignment: .topLeading) {
                            if rawLinkInput.isEmpty {
                                Text("https://lofrancolabs.dev/o?...")
                                    .font(.system(size: 14))
                                    .foregroundStyle(c.muted.opacity(0.6))
                                    .padding(.horizontal, 13)
                                    .padding(.vertical, 16)
                                    .allowsHitTesting(false)
                            }
                            TextEditor(text: $rawLinkInput)
                                .scrollContentBackground(.hidden)
                                .font(.system(size: 14))
                                .foregroundStyle(c.ink)
                                .textInputAutocapitalization(.never)
                                .autocorrectionDisabled()
                                .frame(minHeight: 88, maxHeight: 140)
                                .padding(8)
                        }
                        .background(c.bg)
                        .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
                        .overlay(
                            RoundedRectangle(cornerRadius: 14, style: .continuous)
                                .stroke(isLinkError ? c.debt : c.line, lineWidth: isLinkError ? 1.5 : 1)
                        )
                        .onChange(of: rawLinkInput) { _, _ in
                            errorMessage = nil
                            isLinkError = false
                        }

                        SoftPillBadge(text: "Paste from clipboard", containerColor: c.mint, contentColor: c.primary) {
                            if let clip = UIPasteboard.general.string, !clip.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
                                rawLinkInput = clip
                                errorMessage = nil
                                isLinkError = false
                            } else {
                                errorMessage = "Clipboard is empty."
                            }
                        }

                        if let errorMessage {
                            Text(errorMessage)
                                .font(.system(size: 12, weight: .semibold))
                                .foregroundStyle(c.debt)
                        }

                        HStack(spacing: 10) {
                            OxtopusButton(title: "Cancel", isSecondary: true, action: onDismiss)
                            OxtopusButton(title: "Continue") {
                                switch InviteLinkCodec.decodeFromAnyText(rawLinkInput) {
                                case .success(let payload):
                                    decodedPayload = payload
                                    errorMessage = nil
                                    isLinkError = false
                                case .error(let msg):
                                    errorMessage = msg
                                    isLinkError = true
                                }
                            }
                        }
                    }
                }
                .padding(20)
            }
            .background(c.card.ignoresSafeArea())
            .navigationTitle("Join Trip")
            .navigationBarTitleDisplayMode(.inline)
        }
        .presentationDetents([.medium, .large])
        .presentationDragIndicator(.visible)
        .presentationBackground(c.card)
        .interactiveDismissDisabled(decodedPayload != nil && existingGroupId == nil)
        .alert("Cancel joining?", isPresented: $showCancelConfirm) {
            Button("Stay", role: .cancel) {}
            Button("Cancel joining", role: .destructive) {
                onDismiss()
            }
        } message: {
            Text("If you cancel, you'll need to tap the invite link again to join \"\(decodedPayload?.groupName ?? "this trip")\". Invite links don't expire.")
        }
    }
}
