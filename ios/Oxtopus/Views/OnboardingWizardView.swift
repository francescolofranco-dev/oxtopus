import OxtopusCore
import SwiftUI

struct OnboardingWizardView: View {
    @Environment(\.oxtopusColors) private var c

    let initialName: String
    let needsDisplayName: Bool
    let hasIncomingInvite: Bool
    let isReplay: Bool
    let onComplete: (_ chosenName: String?, _ action: OnboardingCompletionAction) -> Void
    let onDismissReplay: () -> Void

    @State private var currentIndex = 0
    @State private var nameInput: String
    @State private var errorText: String?
    @State private var navigationForward = true
    @FocusState private var isNameFieldFocused: Bool

    init(
        initialName: String = "",
        needsDisplayName: Bool,
        hasIncomingInvite: Bool = false,
        isReplay: Bool = false,
        onComplete: @escaping (_ chosenName: String?, _ action: OnboardingCompletionAction) -> Void,
        onDismissReplay: @escaping () -> Void = {}
    ) {
        self.initialName = initialName
        self.needsDisplayName = needsDisplayName
        self.hasIncomingInvite = hasIncomingInvite
        self.isReplay = isReplay
        self.onComplete = onComplete
        self.onDismissReplay = onDismissReplay
        let prefill = ProfileHelper.needsDisplayName(initialName)
            ? ""
            : initialName.trimmingCharacters(in: .whitespacesAndNewlines)
        _nameInput = State(initialValue: prefill)
    }

    private var steps: [OnboardingWizardStep] {
        OnboardingWizardPolicy.steps(
            needsDisplayName: needsDisplayName,
            hasIncomingInvite: hasIncomingInvite,
            isReplay: isReplay
        )
    }

    private var safeIndex: Int {
        min(max(currentIndex, 0), max(steps.count - 1, 0))
    }

    private var currentStep: OnboardingWizardStep {
        steps[safeIndex]
    }

    private var committedName: String? {
        guard needsDisplayName else { return nil }
        let trimmed = nameInput.trimmingCharacters(in: .whitespacesAndNewlines)
        return trimmed.isEmpty ? nil : trimmed
    }

    private var effectiveDisplayName: String {
        committedName ?? initialName.trimmingCharacters(in: .whitespacesAndNewlines)
    }

    private func goForward(to index: Int) {
        isNameFieldFocused = false
        navigationForward = true
        withAnimation(.easeInOut(duration: 0.24)) {
            currentIndex = min(max(index, 0), steps.count - 1)
        }
    }

    private func goBack() {
        isNameFieldFocused = false
        if safeIndex > 0 {
            navigationForward = false
            withAnimation(.easeInOut(duration: 0.24)) {
                currentIndex = safeIndex - 1
            }
        } else if isReplay {
            onDismissReplay()
        }
    }

    var body: some View {
        VStack(spacing: 0) {
            // Top bar: Back / Close, Progress Pills, Skip
            HStack {
                if safeIndex > 0 {
                    Button(action: goBack) {
                        Image(systemName: "chevron.left")
                            .font(.system(size: 16, weight: .bold))
                            .foregroundStyle(c.ink)
                            .frame(width: 40, height: 40)
                            .background(c.card)
                            .clipShape(Circle())
                    }
                    .buttonStyle(.plain)
                    .accessibilityLabel("Back")
                } else if isReplay {
                    Button(action: onDismissReplay) {
                        Image(systemName: "xmark")
                            .font(.system(size: 14, weight: .bold))
                            .foregroundStyle(c.ink)
                            .frame(width: 40, height: 40)
                            .background(c.card)
                            .clipShape(Circle())
                    }
                    .buttonStyle(.plain)
                    .accessibilityLabel("Close")
                } else {
                    Color.clear.frame(width: 40, height: 40)
                }

                Spacer()

                HStack(spacing: 6) {
                    ForEach(Array(steps.enumerated()), id: \.offset) { index, _ in
                        let isActive = index == safeIndex
                        let isCompleted = index < safeIndex
                        Capsule()
                            .fill(
                                isActive
                                    ? c.primary
                                    : (isCompleted ? c.primary.opacity(0.45) : c.line)
                            )
                            .frame(width: isActive ? 24 : 8, height: 6)
                    }
                }

                Spacer()

                if OnboardingWizardPolicy.canSkipFrom(
                    step: currentStep,
                    needsDisplayName: needsDisplayName,
                    isReplay: isReplay
                ) {
                    Button {
                        isNameFieldFocused = false
                        if let target = OnboardingWizardPolicy.skipTargetIndex(
                            steps: steps,
                            currentIndex: safeIndex,
                            needsDisplayName: needsDisplayName,
                            isReplay: isReplay
                        ) {
                            goForward(to: target)
                        } else {
                            onDismissReplay()
                        }
                    } label: {
                        Text("Skip")
                            .font(.system(size: 14, weight: .semibold))
                            .foregroundStyle(c.muted)
                            .frame(minWidth: 48, alignment: .trailing)
                    }
                    .buttonStyle(.plain)
                } else {
                    Color.clear.frame(width: 48, height: 40)
                }
            }
            .frame(maxWidth: 460)
            .padding(.horizontal, 16)
            .padding(.vertical, 12)

            // Main scrollable step content
            ScrollView {
                VStack {
                    stepContent(for: currentStep)
                        .id(currentStep)
                        .transition(
                            .asymmetric(
                                insertion: .move(edge: navigationForward ? .trailing : .leading).combined(with: .opacity),
                                removal: .move(edge: navigationForward ? .leading : .trailing).combined(with: .opacity)
                            )
                        )
                }
                .frame(maxWidth: 460)
                .padding(.horizontal, 24)
                .padding(.vertical, 18)
                .frame(maxWidth: .infinity)
            }
            .scrollDismissesKeyboard(.interactively)
        }
        .background(c.bg.ignoresSafeArea())
    }

    @ViewBuilder
    private func stepContent(for step: OnboardingWizardStep) -> some View {
        switch step {
        case .welcome:
            welcomeStepContent
        case .howItWorks:
            howItWorksStepContent
        case .yourName:
            yourNameStepContent
        case .firstAction:
            firstActionStepContent
        }
    }

    private var welcomeStepContent: some View {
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
                Text("Split group & trip expenses effortlessly — no accounts, no sign-ups, no friction.")
                    .font(.system(size: 15))
                    .foregroundStyle(c.muted)
                    .multilineTextAlignment(.center)
            }

            CardListContainer(cornerRadius: 24) {
                wizardFeatureRow(
                    icon: "link",
                    colorTheme: .mint,
                    title: "Share one trip link",
                    description: "Invite friends via any chat app. They tap the link and join immediately."
                )
                Divider().overlay(c.line)
                wizardFeatureRow(
                    icon: "chart.pie.fill",
                    colorTheme: .sky,
                    title: "Split any way you like",
                    description: "Equal, exact amounts, percentages, or shares — even across multiple currencies."
                )
                Divider().overlay(c.line)
                wizardFeatureRow(
                    icon: "arrow.triangle.branch",
                    colorTheme: .sand,
                    title: "Settle in fewer transfers",
                    description: "Oxtopus simplifies group debts automatically to minimize who pays whom."
                )
            }

            OxtopusButton(title: "How it works", iconSystemName: "arrow.right") {
                goForward(to: safeIndex + 1)
            }
        }
    }

    private var howItWorksStepContent: some View {
        VStack(spacing: 20) {
            VStack(spacing: 8) {
                Text("How a trip works")
                    .font(.system(size: 26, weight: .heavy))
                    .foregroundStyle(c.ink)
                    .multilineTextAlignment(.center)
                Text("From your first coffee to settling up in three simple steps.")
                    .font(.system(size: 15))
                    .foregroundStyle(c.muted)
                    .multilineTextAlignment(.center)
            }

            CardListContainer(cornerRadius: 24) {
                wizardNumberedStepRow(
                    number: "1",
                    title: "Create or join a trip",
                    description: "Pick a name and currency, or open an invite link from a friend."
                )
                Divider().overlay(c.line)
                wizardNumberedStepRow(
                    number: "2",
                    title: "Log shared expenses",
                    description: "Choose who paid and how to split. Works offline and syncs live."
                )
                Divider().overlay(c.line)
                wizardNumberedStepRow(
                    number: "3",
                    title: "Settle up cleanly",
                    description: "See your live balance anytime and settle with one tap."
                )
            }

            // Concrete Mini Example Card
            VStack(alignment: .leading, spacing: 10) {
                HStack {
                    Text("EXAMPLE · WEEKEND IN LISBON")
                        .font(.system(size: 11, weight: .bold))
                        .tracking(0.7)
                        .foregroundStyle(c.primary)
                    Spacer()
                    SoftPillBadge(
                        text: "3 people",
                        containerColor: c.card,
                        contentColor: c.primary
                    )
                }

                HStack(spacing: 12) {
                    ZStack {
                        RoundedRectangle(cornerRadius: 10, style: .continuous)
                            .fill(c.card)
                        Image(systemName: "fork.knife")
                            .font(.system(size: 15, weight: .semibold))
                            .foregroundStyle(c.primary)
                    }
                    .frame(width: 36, height: 36)

                    VStack(alignment: .leading, spacing: 1) {
                        Text("Dinner at Time Out")
                            .font(.system(size: 14, weight: .bold))
                            .foregroundStyle(c.ink)
                        Text("Paid by Maya")
                            .font(.system(size: 12))
                            .foregroundStyle(c.muted)
                    }

                    Spacer()

                    Text("€60.00")
                        .font(.system(size: 15, weight: .heavy))
                        .foregroundStyle(c.ink)
                }

                Divider().overlay(c.mintDivider)

                HStack(spacing: 8) {
                    Image(systemName: "checkmark")
                        .font(.system(size: 13, weight: .bold))
                        .foregroundStyle(c.primary)
                    Text("Alex & Sam each owe Maya €20.00")
                        .font(.system(size: 13, weight: .semibold))
                        .foregroundStyle(c.primary)
                }
            }
            .padding(16)
            .background(c.mint)
            .clipShape(RoundedRectangle(cornerRadius: 20, style: .continuous))
            .overlay(
                RoundedRectangle(cornerRadius: 20, style: .continuous)
                    .stroke(c.mintBorder, lineWidth: 1)
            )

            OxtopusButton(
                title: needsDisplayName ? "Set up your name" : "Continue",
                iconSystemName: "arrow.right"
            ) {
                goForward(to: safeIndex + 1)
            }
        }
    }

    private var yourNameStepContent: some View {
        let canSubmit = !nameInput.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty

        return VStack(spacing: 20) {
            ZStack {
                RoundedRectangle(cornerRadius: 18, style: .continuous)
                    .fill(c.mint)
                    .frame(width: 56, height: 56)
                Image(systemName: "person.fill")
                    .font(.system(size: 24, weight: .semibold))
                    .foregroundStyle(c.primary)
            }

            VStack(spacing: 8) {
                Text("What should friends call you?")
                    .font(.system(size: 25, weight: .heavy))
                    .foregroundStyle(c.ink)
                    .multilineTextAlignment(.center)
                Text("Your name appears on shared trips and expenses. No account or password required.")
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
                        .focused($isNameFieldFocused)
                        .onSubmit { submitName() }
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

                OxtopusButton(
                    title: hasIncomingInvite ? "Continue to trip invite" : "Continue",
                    isEnabled: canSubmit
                ) {
                    submitName()
                }
            }
            .padding(20)
            .background(c.card)
            .clipShape(RoundedRectangle(cornerRadius: 24, style: .continuous))
            .overlay(
                RoundedRectangle(cornerRadius: 24, style: .continuous)
                    .stroke(c.line, lineWidth: 1)
            )

            Text("You can change this or add an optional email anytime in your profile.")
                .font(.system(size: 12))
                .foregroundStyle(c.muted)
                .multilineTextAlignment(.center)
        }
    }

    private var firstActionStepContent: some View {
        VStack(spacing: 20) {
            ZStack {
                RoundedRectangle(cornerRadius: 18, style: .continuous)
                    .fill(c.mint)
                    .frame(width: 56, height: 56)
                Image(systemName: "airplane")
                    .font(.system(size: 24, weight: .semibold))
                    .foregroundStyle(c.primary)
            }

            VStack(spacing: 8) {
                Text(OnboardingWizardPolicy.firstActionHeadline(
                    displayName: effectiveDisplayName,
                    isReplay: isReplay
                ))
                .font(.system(size: 25, weight: .heavy))
                .foregroundStyle(c.ink)
                .multilineTextAlignment(.center)
                Text("Pick how you'd like to get started:")
                    .font(.system(size: 15))
                    .foregroundStyle(c.muted)
                    .multilineTextAlignment(.center)
            }

            VStack(spacing: 12) {
                firstActionCard(
                    icon: "plus",
                    colorTheme: .mint,
                    title: isReplay ? "Create a new trip" : "Create your first trip",
                    subtitle: "Set a trip name and currency, then invite friends with a link.",
                    highlighted: true
                ) {
                    onComplete(committedName, .createTrip)
                }

                firstActionCard(
                    icon: "link",
                    colorTheme: .sky,
                    title: "Join a friend's trip",
                    subtitle: "Paste an Oxtopus invite link someone shared with you.",
                    highlighted: false
                ) {
                    onComplete(committedName, .joinViaLink)
                }
            }

            Button {
                if isReplay {
                    onDismissReplay()
                } else {
                    onComplete(committedName, .explore)
                }
            } label: {
                Text(isReplay ? "Done" : "Explore the app first")
                    .font(.system(size: 14, weight: .semibold))
                    .foregroundStyle(c.muted)
                    .padding(.vertical, 6)
            }
            .buttonStyle(.plain)
        }
    }

    private func submitName() {
        let trimmed = nameInput.trimmingCharacters(in: .whitespacesAndNewlines)
        if let validationError = ProfileHelper.validateDisplayName(trimmed) {
            errorText = validationError
            return
        }
        isNameFieldFocused = false
        if hasIncomingInvite || safeIndex >= steps.count - 1 {
            onComplete(trimmed, .explore)
        } else {
            goForward(to: safeIndex + 1)
        }
    }

    private func wizardFeatureRow(
        icon: String,
        colorTheme: GroupThemeColor,
        title: String,
        description: String
    ) -> some View {
        let colors = c.tileColors(for: colorTheme)
        return HStack(alignment: .top, spacing: 14) {
            ZStack {
                RoundedRectangle(cornerRadius: 12, style: .continuous)
                    .fill(colors.bg)
                Image(systemName: icon)
                    .font(.system(size: 17, weight: .semibold))
                    .foregroundStyle(colors.fg)
            }
            .frame(width: 40, height: 40)

            VStack(alignment: .leading, spacing: 2) {
                Text(title)
                    .font(.system(size: 15, weight: .bold))
                    .foregroundStyle(c.ink)
                Text(description)
                    .font(.system(size: 13))
                    .foregroundStyle(c.muted)
            }
            Spacer(minLength: 0)
        }
        .padding(16)
    }

    private func wizardNumberedStepRow(
        number: String,
        title: String,
        description: String
    ) -> some View {
        HStack(alignment: .top, spacing: 14) {
            Text(number)
                .font(.system(size: 14, weight: .heavy))
                .foregroundStyle(c.primary)
                .frame(width: 32, height: 32)
                .background(c.mint)
                .clipShape(Circle())

            VStack(alignment: .leading, spacing: 2) {
                Text(title)
                    .font(.system(size: 15, weight: .bold))
                    .foregroundStyle(c.ink)
                Text(description)
                    .font(.system(size: 13))
                    .foregroundStyle(c.muted)
            }
            Spacer(minLength: 0)
        }
        .padding(16)
    }

    private func firstActionCard(
        icon: String,
        colorTheme: GroupThemeColor,
        title: String,
        subtitle: String,
        highlighted: Bool,
        action: @escaping () -> Void
    ) -> some View {
        let colors = c.tileColors(for: colorTheme)
        return Button(action: action) {
            HStack(spacing: 14) {
                ZStack {
                    RoundedRectangle(cornerRadius: 14, style: .continuous)
                        .fill(colors.bg)
                    Image(systemName: icon)
                        .font(.system(size: 18, weight: .bold))
                        .foregroundStyle(colors.fg)
                }
                .frame(width: 44, height: 44)

                VStack(alignment: .leading, spacing: 2) {
                    Text(title)
                        .font(.system(size: 15, weight: .bold))
                        .foregroundStyle(c.ink)
                    Text(subtitle)
                        .font(.system(size: 12))
                        .foregroundStyle(c.muted)
                        .multilineTextAlignment(.leading)
                }

                Spacer(minLength: 4)

                Image(systemName: "arrow.right")
                    .font(.system(size: 14, weight: .bold))
                    .foregroundStyle(highlighted ? c.primary : c.muted)
            }
            .padding(16)
            .background(c.card)
            .clipShape(RoundedRectangle(cornerRadius: 20, style: .continuous))
            .overlay(
                RoundedRectangle(cornerRadius: 20, style: .continuous)
                    .stroke(highlighted ? c.primary : c.line, lineWidth: highlighted ? 1.5 : 1)
            )
        }
        .buttonStyle(.plain)
    }
}
