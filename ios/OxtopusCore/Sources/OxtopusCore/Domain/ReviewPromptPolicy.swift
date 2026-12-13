import Foundation

public struct ReviewPromptState: Codable, Equatable, Sendable {
    public var hasReviewed: Bool
    public var positiveActionCount: Int
    public var settlementCount: Int
    public var promptCount: Int
    public var lastPromptEpochMs: Int64
    public var lastDismissedEpochMs: Int64
    public var reviewedAtEpochMs: Int64

    public init(
        hasReviewed: Bool = false,
        positiveActionCount: Int = 0,
        settlementCount: Int = 0,
        promptCount: Int = 0,
        lastPromptEpochMs: Int64 = 0,
        lastDismissedEpochMs: Int64 = 0,
        reviewedAtEpochMs: Int64 = 0
    ) {
        self.hasReviewed = hasReviewed
        self.positiveActionCount = positiveActionCount
        self.settlementCount = settlementCount
        self.promptCount = promptCount
        self.lastPromptEpochMs = lastPromptEpochMs
        self.lastDismissedEpochMs = lastDismissedEpochMs
        self.reviewedAtEpochMs = reviewedAtEpochMs
    }
}

public struct ReviewPromptEvaluation: Equatable, Sendable {
    public let updatedState: ReviewPromptState
    public let shouldPrompt: Bool

    public init(updatedState: ReviewPromptState, shouldPrompt: Bool) {
        self.updatedState = updatedState
        self.shouldPrompt = shouldPrompt
    }
}

public enum ReviewPromptPolicy {
    public static let minPositiveActions: Int = 3
    public static let maxPrompts: Int = 3
    public static let cooldownMs: Int64 = 14 * 24 * 60 * 60 * 1_000

    public static func recordPositiveAction(
        state: ReviewPromptState,
        isSettlement: Bool,
        nowEpochMs: Int64
    ) -> ReviewPromptEvaluation {
        var next = state
        next.positiveActionCount += 1
        if isSettlement {
            next.settlementCount += 1
        }
        guard !state.hasReviewed, state.promptCount < maxPrompts else {
            return ReviewPromptEvaluation(updatedState: next, shouldPrompt: false)
        }
        let lastInteractionMs = max(state.lastPromptEpochMs, state.lastDismissedEpochMs)
        let cooldownSatisfied = lastInteractionMs == 0 || (nowEpochMs - lastInteractionMs) >= cooldownMs
        let thresholdMet = isSettlement || next.positiveActionCount >= minPositiveActions
        guard cooldownSatisfied, thresholdMet else {
            return ReviewPromptEvaluation(updatedState: next, shouldPrompt: false)
        }
        next.promptCount += 1
        next.lastPromptEpochMs = nowEpochMs
        return ReviewPromptEvaluation(updatedState: next, shouldPrompt: true)
    }

    public static func markReviewed(state: ReviewPromptState, nowEpochMs: Int64) -> ReviewPromptState {
        var next = state
        next.hasReviewed = true
        next.reviewedAtEpochMs = nowEpochMs
        return next
    }

    public static func markDismissed(state: ReviewPromptState, nowEpochMs: Int64) -> ReviewPromptState {
        var next = state
        next.lastDismissedEpochMs = nowEpochMs
        return next
    }
}
