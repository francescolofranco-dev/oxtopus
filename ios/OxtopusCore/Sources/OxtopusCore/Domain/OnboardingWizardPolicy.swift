import Foundation

public enum OnboardingWizardStep: String, CaseIterable, Sendable, Equatable {
    case welcome
    case howItWorks
    case yourName
    case firstAction
}

public enum OnboardingCompletionAction: String, Sendable, Equatable {
    case createTrip
    case joinViaLink
    case explore
}

public enum OnboardingWizardPolicy {
    public static func steps(
        needsDisplayName: Bool,
        hasIncomingInvite: Bool,
        isReplay: Bool
    ) -> [OnboardingWizardStep] {
        if isReplay {
            return [.welcome, .howItWorks, .firstAction]
        }
        if needsDisplayName && hasIncomingInvite {
            return [.welcome, .howItWorks, .yourName]
        }
        if needsDisplayName {
            return [.welcome, .howItWorks, .yourName, .firstAction]
        }
        return [.welcome, .howItWorks, .firstAction]
    }

    public static func canSkipFrom(
        step: OnboardingWizardStep,
        needsDisplayName: Bool,
        isReplay: Bool
    ) -> Bool {
        if isReplay {
            return step != .firstAction
        }
        if needsDisplayName {
            return step == .welcome || step == .howItWorks
        }
        return step != .firstAction
    }

    public static func skipTargetIndex(
        steps: [OnboardingWizardStep],
        currentIndex: Int,
        needsDisplayName: Bool,
        isReplay: Bool
    ) -> Int? {
        if isReplay || !needsDisplayName {
            return nil
        }
        guard let nameIndex = steps.firstIndex(of: .yourName), nameIndex > currentIndex else {
            return nil
        }
        return nameIndex
    }

    public static func firstActionHeadline(
        displayName: String,
        isReplay: Bool
    ) -> String {
        if isReplay {
            return "Ready for your next trip?"
        }
        let trimmed = displayName.trimmingCharacters(in: .whitespacesAndNewlines)
        if !trimmed.isEmpty {
            return "You're all set, \(trimmed)!"
        }
        return "You're all set!"
    }
}
