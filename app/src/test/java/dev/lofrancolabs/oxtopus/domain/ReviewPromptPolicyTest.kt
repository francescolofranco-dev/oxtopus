package dev.lofrancolabs.oxtopus.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReviewPromptPolicyTest {
    @Test
    fun promptsAfterThresholdOrSettlementAndRespectsCooldownAndReviewedState() {
        val t0 = 1_700_000_000_000L
        var state = ReviewPromptState()

        val first = ReviewPromptPolicy.recordPositiveAction(state, isSettlement = false, nowEpochMs = t0)
        assertFalse(first.shouldPrompt)
        state = first.updatedState

        val second = ReviewPromptPolicy.recordPositiveAction(state, isSettlement = false, nowEpochMs = t0 + 1_000L)
        assertFalse(second.shouldPrompt)
        state = second.updatedState

        val third = ReviewPromptPolicy.recordPositiveAction(state, isSettlement = false, nowEpochMs = t0 + 2_000L)
        assertTrue(third.shouldPrompt)
        assertEquals(1, third.updatedState.promptCount)
        state = ReviewPromptPolicy.markDismissed(third.updatedState, nowEpochMs = t0 + 3_000L)

        // Within cooldown: does not prompt even on settlement
        val duringCooldown = ReviewPromptPolicy.recordPositiveAction(
            state = state,
            isSettlement = true,
            nowEpochMs = t0 + 3_000L + ReviewPromptPolicy.COOLDOWN_MS - 1_000L
        )
        assertFalse(duringCooldown.shouldPrompt)

        // After cooldown: prompts again
        val afterCooldown = ReviewPromptPolicy.recordPositiveAction(
            state = duringCooldown.updatedState,
            isSettlement = true,
            nowEpochMs = t0 + 3_000L + ReviewPromptPolicy.COOLDOWN_MS
        )
        assertTrue(afterCooldown.shouldPrompt)
        assertEquals(2, afterCooldown.updatedState.promptCount)

        // Once reviewed: never prompts again
        val reviewed = ReviewPromptPolicy.markReviewed(afterCooldown.updatedState, nowEpochMs = t0 + 3_000L + ReviewPromptPolicy.COOLDOWN_MS + 1_000L)
        assertTrue(reviewed.hasReviewed)
        val afterReview = ReviewPromptPolicy.recordPositiveAction(
            state = reviewed,
            isSettlement = true,
            nowEpochMs = t0 + 10L * ReviewPromptPolicy.COOLDOWN_MS
        )
        assertFalse(afterReview.shouldPrompt)
    }
}
