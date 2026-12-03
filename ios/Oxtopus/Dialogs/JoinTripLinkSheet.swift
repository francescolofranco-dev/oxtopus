import OxtopusCore
import SwiftUI
import UIKit

struct JoinTripLinkSheet: View {
    @Environment(\.oxtopusColors) private var c
    let initialPayload: SharedTripPayload?
    let defaultUserName: String
    let initialError: String?
    let onDismiss: () -> Void
    let onJoinTrip: (SharedTripPayload, String?, String?, GroupThemeColor) -> Void

    @State private var decodedPayload: SharedTripPayload?
    @State private var rawLinkInput = ""
    @State private var errorMessage: String?

    @State private var selectedExistingSyncKey: String?
    @State private var joinAsNew = false
    @State private var newNameInput = ""
    @State private var newMemberColor: GroupThemeColor = .mint

    init(
        initialPayload: SharedTripPayload?,
        defaultUserName: String,
        initialError: String? = nil,
        onDismiss: @escaping () -> Void,
        onJoinTrip: @escaping (SharedTripPayload, String?, String?, GroupThemeColor) -> Void
    ) {
        self.initialPayload = initialPayload
        self.defaultUserName = defaultUserName
        self.initialError = initialError
        self.onDismiss = onDismiss
        self.onJoinTrip = onJoinTrip
        _decodedPayload = State(initialValue: initialPayload)
        _errorMessage = State(initialValue: initialError)
        _joinAsNew = State(initialValue: initialPayload?.members.isEmpty == true)
        let prefill: String
        if defaultUserName.caseInsensitiveCompare("You") == .orderedSame ||
            (initialPayload?.members.contains { $0.name.caseInsensitiveCompare(defaultUserName) == .orderedSame } == true) {
            prefill = ""
        } else {
            prefill = defaultUserName
        }
        _newNameInput = State(initialValue: prefill)
    }

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 14) {
                    if let payload = decodedPayload {
                        Text("NO LOGIN REQUIRED")
                            .font(.system(size: 11, weight: .bold))
                            .tracking(0.8)
                            .foregroundStyle(c.primary)
                        Text("Join \"\(payload.groupName)\"")
                            .font(.system(size: 19, weight: .bold))
                            .foregroundStyle(c.ink)

                        HStack(spacing: 12) {
                            CategoryTile(
                                iconKey: IconKey.fromName(payload.iconKey, default: .plane),
                                colorTheme: GroupThemeColor.fromName(payload.colorKey, default: .sand),
                                size: 44
                            )
                            VStack(alignment: .leading, spacing: 2) {
                                Text("Shared by \(payload.sharedByName)")
                                    .font(.system(size: 14, weight: .bold))
                                    .foregroundStyle(c.ink)
                                Text("\(payload.members.count) people · \(payload.expenses.count) expenses · Instant access")
                                    .font(.system(size: 12))
                                    .foregroundStyle(c.muted)
                            }
                            Spacer()
                        }
                        .padding(14)
                        .background(c.mint)
                        .clipShape(RoundedRectangle(cornerRadius: 18, style: .continuous))
                        .overlay(
                            RoundedRectangle(cornerRadius: 18, style: .continuous)
                                .stroke(c.mintBorder, lineWidth: 1)
                        )

                        Text("Who are you in this trip?")
                            .font(.system(size: 13, weight: .bold))
                            .foregroundStyle(c.ink)

                        if !payload.members.isEmpty {
                            VStack(spacing: 8) {
                                ForEach(payload.members, id: \.syncKey) { member in
                                    let selected = !joinAsNew && selectedExistingSyncKey == member.syncKey
                                    let tempMember = Member(id: 0, name: member.name, isCurrentUser: false)
                                    Button {
                                        selectedExistingSyncKey = member.syncKey
                                        joinAsNew = false
                                        errorMessage = nil
                                    } label: {
                                        HStack(spacing: 10) {
                                            MemberAvatar(
                                                initials: tempMember.initials,
                                                colorTheme: GroupThemeColor.fromName(member.avatarColorKey, default: .sand),
                                                size: 32
                                            )
                                            Text(member.name)
                                                .font(.system(size: 14, weight: .semibold))
                                                .foregroundStyle(c.ink)
                                            Spacer()
                                            if selected {
                                                Image(systemName: "checkmark.circle.fill")
                                                    .foregroundStyle(c.primary)
                                            }
                                        }
                                        .padding(12)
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
                        }

                        Button {
                            joinAsNew = true
                            selectedExistingSyncKey = nil
                            errorMessage = nil
                        } label: {
                            HStack {
                                Image(systemName: "person.badge.plus")
                                    .foregroundStyle(c.primary)
                                Text("I'm new — add my name to this trip")
                                    .font(.system(size: 14, weight: .semibold))
                                    .foregroundStyle(c.ink)
                                Spacer()
                                if joinAsNew {
                                    Image(systemName: "checkmark.circle.fill")
                                        .foregroundStyle(c.primary)
                                }
                            }
                            .padding(12)
                            .background(joinAsNew ? c.mint : c.bg)
                            .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
                            .overlay(
                                RoundedRectangle(cornerRadius: 14, style: .continuous)
                                    .stroke(joinAsNew ? c.primary : c.line, lineWidth: 1)
                            )
                        }
                        .buttonStyle(.plain)

                        if joinAsNew {
                            TextField("Your name", text: $newNameInput)
                                .textInputAutocapitalization(.words)
                                .padding(12)
                                .background(c.bg)
                                .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                                .overlay(
                                    RoundedRectangle(cornerRadius: 12, style: .continuous)
                                        .stroke(c.line, lineWidth: 1)
                                )
                                .onChange(of: newNameInput) { _, _ in errorMessage = nil }

                            HStack(spacing: 8) {
                                ForEach(GroupThemeColor.allCases, id: \.rawValue) { color in
                                    let selected = color == newMemberColor
                                    SoftPillBadge(
                                        text: color.label,
                                        containerColor: selected ? c.mint : c.bg,
                                        contentColor: selected ? c.primary : c.muted
                                    ) {
                                        newMemberColor = color
                                    }
                                }
                            }
                        }

                        if let errorMessage {
                            Text(errorMessage)
                                .font(.system(size: 12, weight: .semibold))
                                .foregroundStyle(c.debt)
                        }

                        HStack(spacing: 10) {
                            OxtopusButton(title: "Cancel", isSecondary: true, action: onDismiss)
                            OxtopusButton(title: "Join trip") {
                                if joinAsNew {
                                    let trimmed = newNameInput.trimmingCharacters(in: .whitespacesAndNewlines)
                                    guard !trimmed.isEmpty else {
                                        errorMessage = "Enter your name to join."
                                        return
                                    }
                                    onJoinTrip(payload, nil, trimmed, newMemberColor)
                                } else if let claimed = selectedExistingSyncKey {
                                    onJoinTrip(payload, claimed, nil, newMemberColor)
                                } else {
                                    errorMessage = "Select your name or choose \"I'm new\"."
                                }
                            }
                        }
                    } else {
                        Text("NO ACCOUNT NEEDED")
                            .font(.system(size: 11, weight: .bold))
                            .tracking(0.8)
                            .foregroundStyle(c.primary)
                        Text("Join a shared trip")
                            .font(.system(size: 19, weight: .bold))
                            .foregroundStyle(c.ink)
                        Text("Paste an Oxtopus invite link sent by a friend.")
                            .font(.system(size: 13))
                            .foregroundStyle(c.muted)

                        TextEditor(text: $rawLinkInput)
                            .frame(minHeight: 84)
                            .padding(8)
                            .background(c.bg)
                            .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
                            .overlay(
                                RoundedRectangle(cornerRadius: 14, style: .continuous)
                                    .stroke(c.line, lineWidth: 1)
                            )
                            .onChange(of: rawLinkInput) { _, _ in errorMessage = nil }

                        SoftPillBadge(text: "Paste from clipboard", containerColor: c.mint, contentColor: c.primary) {
                            if let clip = UIPasteboard.general.string, !clip.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
                                rawLinkInput = clip
                                errorMessage = nil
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
                                case .error(let msg):
                                    errorMessage = msg
                                }
                            }
                        }
                    }
                }
                .padding(20)
            }
            .background(c.card.ignoresSafeArea())
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Close", action: onDismiss)
                }
            }
        }
    }
}
