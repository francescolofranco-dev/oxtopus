package dev.lofrancolabs.oxtopus.domain

data class ReviewPromptState(
    val hasReviewed: Boolean = false,
    val positiveActionCount: Int = 0,
    val settlementCount: Int = 0,
    val promptCount: Int = 0,
    val lastPromptEpochMs: Long = 0L,
    val lastDismissedEpochMs: Long = 0L,
    val reviewedAtEpochMs: Long = 0L
)

data class ReviewPromptEvaluation(
    val updatedState: ReviewPromptState,
    val shouldPrompt: Boolean
)

object ReviewPromptPolicy {
    const val MIN_POSITIVE_ACTIONS: Int = 3
    const val MAX_PROMPTS: Int = 3
    const val COOLDOWN_MS: Long = 14L * 24L * 60L * 60L * 1000L

    fun recordPositiveAction(
        state: ReviewPromptState,
        isSettlement: Boolean,
        nowEpochMs: Long
    ): ReviewPromptEvaluation {
        val nextActions = state.positiveActionCount + 1
        val nextSettlements = state.settlementCount + if (isSettlement) 1 else 0
        val incremented = state.copy(
            positiveActionCount = nextActions,
            settlementCount = nextSettlements
        )
        if (state.hasReviewed || state.promptCount >= MAX_PROMPTS) {
            return ReviewPromptEvaluation(updatedState = incremented, shouldPrompt = false)
        }
        val lastInteractionMs = maxOf(state.lastPromptEpochMs, state.lastDismissedEpochMs)
        val cooldownSatisfied = lastInteractionMs == 0L || (nowEpochMs - lastInteractionMs) >= COOLDOWN_MS
        val thresholdMet = isSettlement || nextActions >= MIN_POSITIVE_ACTIONS
        if (!cooldownSatisfied || !thresholdMet) {
            return ReviewPromptEvaluation(updatedState = incremented, shouldPrompt = false)
        }
        return ReviewPromptEvaluation(
            updatedState = incremented.copy(
                promptCount = state.promptCount + 1,
                lastPromptEpochMs = nowEpochMs
            ),
            shouldPrompt = true
        )
    }

    fun markReviewed(state: ReviewPromptState, nowEpochMs: Long): ReviewPromptState {
        return state.copy(
            hasReviewed = true,
            reviewedAtEpochMs = nowEpochMs
        )
    }

    fun markDismissed(state: ReviewPromptState, nowEpochMs: Long): ReviewPromptState {
        return state.copy(
            lastDismissedEpochMs = nowEpochMs
        )
    }
}
