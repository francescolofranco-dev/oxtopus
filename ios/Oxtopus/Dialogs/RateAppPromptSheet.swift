import SwiftUI

struct RateAppPromptSheet: View {
    @Environment(\.oxtopusColors) private var c
    let onRateNow: () -> Void
    let onDismissLater: () -> Void
    let onAlreadyRated: () -> Void

    var body: some View {
        VStack(spacing: 14) {
            ZStack {
                RoundedRectangle(cornerRadius: 16, style: .continuous)
                    .fill(c.mint)
                    .frame(width: 54, height: 54)
                Image(systemName: "star.fill")
                    .font(.system(size: 24, weight: .semibold))
                    .foregroundStyle(c.primary)
            }
            .padding(.top, 8)

            VStack(spacing: 6) {
                Text("Enjoying Oxtopus?")
                    .font(.system(size: 20, weight: .bold))
                    .foregroundStyle(c.ink)
                    .multilineTextAlignment(.center)

                Text("If Oxtopus has made splitting trip expenses easier, a quick rating on the App Store helps others discover it.")
                    .font(.system(size: 14))
                    .foregroundStyle(c.muted)
                    .multilineTextAlignment(.center)
                    .fixedSize(horizontal: false, vertical: true)
            }

            VStack(spacing: 8) {
                OxtopusButton(title: "Rate on the App Store", iconSystemName: "star.fill", action: onRateNow)
                OxtopusButton(title: "Maybe later", isSecondary: true, action: onDismissLater)
                Button(action: onAlreadyRated) {
                    Text("I already rated")
                        .font(.system(size: 13, weight: .semibold))
                        .foregroundStyle(c.muted)
                        .padding(.vertical, 6)
                }
                .buttonStyle(.plain)
            }
            .padding(.top, 4)
        }
        .padding(.horizontal, 22)
        .padding(.vertical, 16)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background(c.card.ignoresSafeArea())
    }
}
