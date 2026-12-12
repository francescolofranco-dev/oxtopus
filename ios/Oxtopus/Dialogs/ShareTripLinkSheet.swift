import OxtopusCore
import SwiftUI
import UIKit

struct ShareTripLinkSheet: View {
    @Environment(\.oxtopusColors) private var c
    let payload: SharedTripPayload
    let onDismiss: () -> Void
    let onPreviewJoinFlow: (SharedTripPayload) -> Void

    @State private var copied = false

    private var deepLink: String {
        InviteLinkCodec.buildDeepLink(payload)
    }

    private var shareMessage: String {
        InviteLinkCodec.buildShareMessage(payload)
    }

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 14) {
                    Text("NO LOGIN REQUIRED")
                        .font(.system(size: 11, weight: .bold))
                        .tracking(0.8)
                        .foregroundStyle(c.primary)

                    HStack(spacing: 12) {
                        CategoryTile(
                            iconKey: IconKey.fromName(payload.iconKey, default: .users),
                            colorTheme: GroupThemeColor.fromName(payload.colorKey, default: .mint),
                            size: 44
                        )
                        VStack(alignment: .leading, spacing: 2) {
                            Text("Invite friends to \(payload.groupName)")
                                .font(.system(size: 17, weight: .bold))
                                .foregroundStyle(c.ink)
                            let memberLabel = payload.members.count == 1 ? "1 member" : "\(payload.members.count) members"
                            let expenseLabel = payload.expenses.count == 1 ? "1 expense" : "\(payload.expenses.count) expenses"
                            Text("\(memberLabel) · \(expenseLabel)")
                                .font(.system(size: 13))
                                .foregroundStyle(c.muted)
                        }
                    }

                    Text("Send this unique trip link to friends. If they don't have Oxtopus installed yet, opening the link prompts them to install it and join the trip \"\(payload.groupName)\" directly.")
                        .font(.system(size: 13))
                        .foregroundStyle(c.muted)

                    Text(deepLink)
                        .font(.system(size: 12))
                        .foregroundStyle(c.ink)
                        .lineLimit(2)
                        .padding(12)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .background(c.bg)
                        .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
                        .overlay(
                            RoundedRectangle(cornerRadius: 14, style: .continuous)
                                .stroke(c.line, lineWidth: 1)
                        )

                    ShareLink(item: shareMessage, subject: Text("Join the trip \"\(payload.groupName)\" on Oxtopus")) {
                        HStack(spacing: 8) {
                            Image(systemName: "square.and.arrow.up")
                                .font(.system(size: 14, weight: .bold))
                            Text("Share invite link")
                                .font(.system(size: 14, weight: .bold))
                        }
                        .frame(maxWidth: .infinity)
                        .frame(height: 48)
                        .foregroundStyle(c.onPrimary)
                        .background(c.primary)
                        .clipShape(RoundedRectangle(cornerRadius: 15, style: .continuous))
                    }

                    HStack(spacing: 10) {
                        OxtopusButton(title: "Close", isSecondary: true, action: onDismiss)
                        OxtopusButton(
                            title: copied ? "Copied!" : "Copy link",
                            iconSystemName: copied ? "checkmark" : "link",
                            isSecondary: true
                        ) {
                            UIPasteboard.general.string = deepLink
                            copied = true
                        }
                    }

                    Button {
                        onPreviewJoinFlow(payload)
                    } label: {
                        Text("Preview friend join screen")
                            .font(.system(size: 13, weight: .semibold))
                            .foregroundStyle(c.primary)
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 8)
                    }
                    .buttonStyle(.plain)
                }
                .padding(20)
            }
            .background(c.card.ignoresSafeArea())
            .navigationTitle("Share trip")
            .navigationBarTitleDisplayMode(.inline)
        }
        .presentationDetents([.medium, .large])
        .presentationDragIndicator(.visible)
        .presentationBackground(c.card)
    }
}
