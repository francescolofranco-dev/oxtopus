import OxtopusCore
import SwiftUI

struct WelcomeNameView: View {
    @Environment(\.oxtopusColors) private var c
    let onSaveName: (String) -> Void

    @State private var nameInput = ""
    @State private var errorText: String?

    private var canSubmit: Bool {
        !nameInput.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
    }

    var body: some View {
        ScrollView {
            VStack(spacing: 20) {
                ZStack {
                    RoundedRectangle(cornerRadius: 20, style: .continuous)
                        .fill(c.primary)
                        .frame(width: 64, height: 64)
                    OctopusLogoView(tint: c.mint, eyeColor: c.primary)
                        .frame(width: 50, height: 50)
                }

                VStack(spacing: 8) {
                    Text("Welcome to Oxtopus")
                        .font(.system(size: 26, weight: .heavy))
                        .foregroundStyle(c.ink)
                        .multilineTextAlignment(.center)
                    Text("What should your friends call you? Your name appears on shared trips and expenses.")
                        .font(.system(size: 15))
                        .foregroundStyle(c.muted)
                        .multilineTextAlignment(.center)
                }

                VStack(alignment: .leading, spacing: 14) {
                    VStack(alignment: .leading, spacing: 6) {
                        Text("Your name")
                            .font(.system(size: 13, weight: .semibold))
                            .foregroundStyle(c.muted)

                        TextField("e.g. Alex", text: $nameInput)
                            .foregroundStyle(c.ink)
                            .textInputAutocapitalization(.words)
                            .submitLabel(.done)
                            .onSubmit { submit() }
                            .padding(12)
                            .background(c.bg)
                            .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                            .overlay(
                                RoundedRectangle(cornerRadius: 12, style: .continuous)
                                    .stroke(errorText != nil ? c.debt : c.line, lineWidth: errorText != nil ? 1.5 : 1)
                            )
                            .onChange(of: nameInput) { _, _ in
                                errorText = nil
                            }
                    }

                    if let errorText {
                        Text(errorText)
                            .font(.system(size: 12, weight: .semibold))
                            .foregroundStyle(c.debt)
                    }

                    OxtopusButton(title: "Continue", isEnabled: canSubmit) {
                        submit()
                    }
                }
                .padding(20)
                .background(c.card)
                .clipShape(RoundedRectangle(cornerRadius: 24, style: .continuous))
                .overlay(
                    RoundedRectangle(cornerRadius: 24, style: .continuous)
                        .stroke(c.line, lineWidth: 1)
                )

                Text("You can change this anytime in your profile.")
                    .font(.system(size: 12))
                    .foregroundStyle(c.muted)
                    .multilineTextAlignment(.center)
            }
            .frame(maxWidth: 460)
            .padding(.horizontal, 24)
            .padding(.vertical, 40)
            .frame(maxWidth: .infinity)
        }
        .background(c.bg.ignoresSafeArea())
    }

    private func submit() {
        let trimmed = nameInput.trimmingCharacters(in: .whitespacesAndNewlines)
        if let validationError = ProfileHelper.validateDisplayName(trimmed) {
            errorText = validationError
            return
        }
        onSaveName(trimmed)
    }
}
