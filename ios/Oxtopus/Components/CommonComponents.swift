import OxtopusCore
import SwiftUI
import UIKit

struct LocalPhotoImage: View {
    let path: String?

    var body: some View {
        if let path, !path.isEmpty, let uiImage = UIImage(contentsOfFile: path) {
            Image(uiImage: uiImage)
                .resizable()
                .scaledToFill()
        }
    }
}

struct TopBrandBar: View {
    @Environment(\.oxtopusColors) private var c
    let initials: String
    let avatarPhotoPath: String?
    let onAvatarClick: () -> Void

    var body: some View {
        HStack {
            HStack(spacing: 10) {
                ZStack {
                    RoundedRectangle(cornerRadius: 13, style: .continuous)
                        .fill(c.primary)
                        .frame(width: 40, height: 40)
                    OctopusLogoView(tint: c.mint, eyeColor: c.primary)
                        .frame(width: 34, height: 34)
                }
                Text("Oxtopus")
                    .font(.system(size: 22, weight: .heavy))
                    .foregroundStyle(c.ink)
            }

            Spacer()

            Button(action: onAvatarClick) {
                ZStack {
                    Circle()
                        .fill(c.avatarBg)
                        .frame(width: 40, height: 40)
                    if let avatarPhotoPath, !avatarPhotoPath.isEmpty, let uiImage = UIImage(contentsOfFile: avatarPhotoPath) {
                        Image(uiImage: uiImage)
                            .resizable()
                            .scaledToFill()
                            .frame(width: 40, height: 40)
                            .clipShape(Circle())
                    } else {
                        Text(initials)
                            .font(.system(size: 13, weight: .bold))
                            .foregroundStyle(c.avatarFg)
                    }
                }
            }
            .buttonStyle(.plain)
            .accessibilityLabel("Profile")
        }
        .padding(.bottom, 18)
    }
}

struct ScreenHeader: View {
    @Environment(\.oxtopusColors) private var c
    let eyebrow: String
    let title: String
    let subtitle: String

    var body: some View {
        VStack(alignment: .leading, spacing: 6) {
            Text(eyebrow.uppercased())
                .font(.system(size: 11, weight: .bold))
                .tracking(0.8)
                .foregroundStyle(c.muted)
            Text(title)
                .font(.system(size: 28, weight: .heavy))
                .foregroundStyle(c.ink)
            Text(subtitle)
                .font(.system(size: 15))
                .foregroundStyle(c.muted)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }
}

struct SectionHeader: View {
    @Environment(\.oxtopusColors) private var c
    let title: String

    var body: some View {
        Text(title)
            .font(.system(size: 13, weight: .bold))
            .foregroundStyle(c.muted)
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(.top, 18)
            .padding(.bottom, 8)
    }
}

struct CardListContainer<Content: View>: View {
    @Environment(\.oxtopusColors) private var c
    let cornerRadius: CGFloat
    @ViewBuilder let content: () -> Content

    init(cornerRadius: CGFloat = 20, @ViewBuilder content: @escaping () -> Content) {
        self.cornerRadius = cornerRadius
        self.content = content
    }

    var body: some View {
        VStack(spacing: 0) {
            content()
        }
        .background(c.card)
        .clipShape(RoundedRectangle(cornerRadius: cornerRadius, style: .continuous))
        .overlay(
            RoundedRectangle(cornerRadius: cornerRadius, style: .continuous)
                .stroke(c.line, lineWidth: 1)
        )
    }
}

struct CategoryTile: View {
    @Environment(\.oxtopusColors) private var c
    let iconKey: IconKey
    var colorTheme: GroupThemeColor = .mint
    var size: CGFloat = 44
    var cornerRadius: CGFloat = 15
    var iconSize: CGFloat = 20
    var customPhotoPath: String? = nil

    var body: some View {
        let colors = c.tileColors(for: colorTheme)
        ZStack {
            RoundedRectangle(cornerRadius: cornerRadius, style: .continuous)
                .fill(colors.bg)
            if let customPhotoPath, !customPhotoPath.isEmpty, let uiImage = UIImage(contentsOfFile: customPhotoPath) {
                Image(uiImage: uiImage)
                    .resizable()
                    .scaledToFill()
                    .frame(width: size, height: size)
                    .clipShape(RoundedRectangle(cornerRadius: cornerRadius, style: .continuous))
            } else {
                Image(systemName: iconKey.sfSymbolName)
                    .font(.system(size: iconSize, weight: .semibold))
                    .foregroundStyle(colors.fg)
            }
        }
        .frame(width: size, height: size)
    }
}

struct MemberAvatar: View {
    @Environment(\.oxtopusColors) private var c
    let initials: String
    var colorTheme: GroupThemeColor = .sand
    var size: CGFloat = 40
    var avatarPhotoPath: String? = nil

    var body: some View {
        let colors = c.tileColors(for: colorTheme)
        ZStack {
            Circle()
                .fill(colors.bg)
            if let avatarPhotoPath, !avatarPhotoPath.isEmpty, let uiImage = UIImage(contentsOfFile: avatarPhotoPath) {
                Image(uiImage: uiImage)
                    .resizable()
                    .scaledToFill()
                    .frame(width: size, height: size)
                    .clipShape(Circle())
            } else {
                Text(initials)
                    .font(.system(size: max(9, size * 0.32), weight: .bold))
                    .foregroundStyle(colors.fg)
            }
        }
        .frame(width: size, height: size)
    }
}

struct OxtopusButton: View {
    @Environment(\.oxtopusColors) private var c
    let title: String
    var iconSystemName: String? = nil
    var isSecondary: Bool = false
    var isEnabled: Bool = true
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack(spacing: 8) {
                if let iconSystemName {
                    Image(systemName: iconSystemName)
                        .font(.system(size: 14, weight: .bold))
                }
                Text(title)
                    .font(.system(size: 14, weight: .bold))
                    .lineLimit(1)
            }
            .frame(maxWidth: .infinity)
            .frame(height: 48)
            .foregroundStyle(isSecondary ? c.ink : c.onPrimary)
            .background(isSecondary ? c.bg : c.primary)
            .opacity(isEnabled ? 1.0 : 0.45)
            .clipShape(RoundedRectangle(cornerRadius: 15, style: .continuous))
            .overlay(
                RoundedRectangle(cornerRadius: 15, style: .continuous)
                    .stroke(isSecondary ? c.line : Color.clear, lineWidth: 1)
            )
        }
        .buttonStyle(.plain)
        .disabled(!isEnabled)
    }
}

struct SoftPillBadge: View {
    let text: String
    let containerColor: Color
    let contentColor: Color
    var action: (() -> Void)? = nil

    var body: some View {
        Group {
            if let action {
                Button(action: action) {
                    pillBody
                }
                .buttonStyle(.plain)
            } else {
                pillBody
            }
        }
    }

    private var pillBody: some View {
        Text(text)
            .font(.system(size: 12, weight: .bold))
            .foregroundStyle(contentColor)
            .padding(.horizontal, 12)
            .padding(.vertical, 6)
            .background(containerColor)
            .clipShape(Capsule())
    }
}

struct TripCoverPickerCard: View {
    @Environment(\.oxtopusColors) private var c
    let tripName: String
    let customPhotoPath: String?
    let onPickPhoto: () -> Void
    var onRemovePhoto: (() -> Void)? = nil

    var body: some View {
        ZStack(alignment: .bottomLeading) {
            LinearGradient(
                colors: [Color(hex: 0x102A1E), Color(hex: 0x1F5F3D), Color(hex: 0x133323)],
                startPoint: .topLeading,
                endPoint: .bottomTrailing
            )

            if let customPhotoPath, !customPhotoPath.isEmpty, let uiImage = UIImage(contentsOfFile: customPhotoPath) {
                Color.clear
                    .overlay {
                        Image(uiImage: uiImage)
                            .resizable()
                            .scaledToFill()
                    }
                    .clipped()
            } else {
                Image(systemName: "airplane")
                    .font(.system(size: 48))
                    .foregroundStyle(Color.white.opacity(0.16))
                    .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topTrailing)
                    .padding(16)
            }

            LinearGradient(
                colors: [Color.black.opacity(0.15), Color.black.opacity(0.70)],
                startPoint: .top,
                endPoint: .bottom
            )

            HStack {
                VStack(alignment: .leading, spacing: 2) {
                    Text(tripName.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty ? "New trip" : tripName)
                        .font(.system(size: 16, weight: .bold))
                        .foregroundStyle(.white)
                        .lineLimit(1)
                    Text(customPhotoPath == nil ? "Tap to add cover photo" : "Tap to change cover photo")
                        .font(.system(size: 11, weight: .medium))
                        .foregroundStyle(Color.white.opacity(0.85))
                }
                Spacer()
                if let onRemovePhoto {
                    Button(action: onRemovePhoto) {
                        Image(systemName: "trash")
                            .font(.system(size: 13, weight: .semibold))
                            .foregroundStyle(.white)
                            .padding(8)
                            .background(Color.black.opacity(0.5))
                            .clipShape(Circle())
                    }
                    .buttonStyle(.plain)
                }
            }
            .padding(14)
        }
        .frame(height: 112)
        .clipShape(RoundedRectangle(cornerRadius: 18, style: .continuous))
        .contentShape(RoundedRectangle(cornerRadius: 18, style: .continuous))
        .onTapGesture(perform: onPickPhoto)
    }
}

struct ConfirmationToast: View {
    @Environment(\.oxtopusColors) private var c
    let title: String
    let subtitle: String?
    let onDismiss: () -> Void

    var body: some View {
        let containerColor = c.isDark ? Color(hex: 0x1D3328) : c.ink
        let titleColor = c.isDark ? c.ink : Color.white
        let subtitleColor = c.isDark ? c.muted : Color.white.opacity(0.78)
        let badgeBg = c.isDark ? c.primary : c.mint
        let badgeFg = c.isDark ? c.onPrimary : c.primary

        Button(action: onDismiss) {
            HStack(spacing: 12) {
                ZStack {
                    Circle()
                        .fill(badgeBg)
                        .frame(width: 30, height: 30)
                    Image(systemName: "checkmark")
                        .font(.system(size: 13, weight: .bold))
                        .foregroundStyle(badgeFg)
                }

                VStack(alignment: .leading, spacing: 1) {
                    Text(title)
                        .font(.system(size: 14, weight: .bold))
                        .foregroundStyle(titleColor)
                        .lineLimit(1)
                    if let subtitle, !subtitle.isEmpty {
                        Text(subtitle)
                            .font(.system(size: 12, weight: .medium))
                            .foregroundStyle(subtitleColor)
                            .lineLimit(1)
                    }
                }
            }
            .padding(.horizontal, 14)
            .padding(.vertical, 12)
            .background(containerColor)
            .clipShape(RoundedRectangle(cornerRadius: 18, style: .continuous))
            .overlay(
                RoundedRectangle(cornerRadius: 18, style: .continuous)
                    .stroke(c.isDark ? c.mintDivider : Color.clear, lineWidth: 1)
            )
            .shadow(color: Color.black.opacity(c.isDark ? 0.42 : 0.22), radius: 12, y: 6)
        }
        .buttonStyle(.plain)
        .accessibilityElement(children: .combine)
        .accessibilityAddTraits(.isStaticText)
    }
}
