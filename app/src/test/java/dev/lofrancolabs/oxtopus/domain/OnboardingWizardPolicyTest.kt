package dev.lofrancolabs.oxtopus.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OnboardingWizardPolicyTest {

    @Test
    fun steps_firstRunWithoutInvite_includesAllFourSteps() {
        val steps = OnboardingWizardPolicy.steps(
            needsDisplayName = true,
            hasIncomingInvite = false,
            isReplay = false
        )
        assertEquals(
            listOf(
                OnboardingWizardStep.WELCOME,
                OnboardingWizardStep.HOW_IT_WORKS,
                OnboardingWizardStep.YOUR_NAME,
                OnboardingWizardStep.FIRST_ACTION
            ),
            steps
        )
    }

    @Test
    fun steps_firstRunWithIncomingInvite_omitsFirstAction() {
        val steps = OnboardingWizardPolicy.steps(
            needsDisplayName = true,
            hasIncomingInvite = true,
            isReplay = false
        )
        assertEquals(
            listOf(
                OnboardingWizardStep.WELCOME,
                OnboardingWizardStep.HOW_IT_WORKS,
                OnboardingWizardStep.YOUR_NAME
            ),
            steps
        )
    }

    @Test
    fun steps_replay_omitsYourName() {
        val steps = OnboardingWizardPolicy.steps(
            needsDisplayName = true,
            hasIncomingInvite = true,
            isReplay = true
        )
        assertEquals(
            listOf(
                OnboardingWizardStep.WELCOME,
                OnboardingWizardStep.HOW_IT_WORKS,
                OnboardingWizardStep.FIRST_ACTION
            ),
            steps
        )
    }

    @Test
    fun steps_existingUserNotReplay_omitsYourName() {
        val steps = OnboardingWizardPolicy.steps(
            needsDisplayName = false,
            hasIncomingInvite = false,
            isReplay = false
        )
        assertEquals(
            listOf(
                OnboardingWizardStep.WELCOME,
                OnboardingWizardStep.HOW_IT_WORKS,
                OnboardingWizardStep.FIRST_ACTION
            ),
            steps
        )
    }

    @Test
    fun canSkipFrom_firstRun_onlyBeforeNameStep() {
        assertTrue(OnboardingWizardPolicy.canSkipFrom(OnboardingWizardStep.WELCOME, needsDisplayName = true, isReplay = false))
        assertTrue(OnboardingWizardPolicy.canSkipFrom(OnboardingWizardStep.HOW_IT_WORKS, needsDisplayName = true, isReplay = false))
        assertFalse(OnboardingWizardPolicy.canSkipFrom(OnboardingWizardStep.YOUR_NAME, needsDisplayName = true, isReplay = false))
        assertFalse(OnboardingWizardPolicy.canSkipFrom(OnboardingWizardStep.FIRST_ACTION, needsDisplayName = true, isReplay = false))
    }

    @Test
    fun canSkipFrom_replay_allowedExceptFinalStep() {
        assertTrue(OnboardingWizardPolicy.canSkipFrom(OnboardingWizardStep.WELCOME, needsDisplayName = false, isReplay = true))
        assertTrue(OnboardingWizardPolicy.canSkipFrom(OnboardingWizardStep.HOW_IT_WORKS, needsDisplayName = false, isReplay = true))
        assertFalse(OnboardingWizardPolicy.canSkipFrom(OnboardingWizardStep.FIRST_ACTION, needsDisplayName = false, isReplay = true))
    }

    @Test
    fun skipTargetIndex_firstRunJumpsToYourName() {
        val steps = OnboardingWizardPolicy.steps(
            needsDisplayName = true,
            hasIncomingInvite = false,
            isReplay = false
        )
        assertEquals(
            2,
            OnboardingWizardPolicy.skipTargetIndex(steps, currentIndex = 0, needsDisplayName = true, isReplay = false)
        )
        assertEquals(
            2,
            OnboardingWizardPolicy.skipTargetIndex(steps, currentIndex = 1, needsDisplayName = true, isReplay = false)
        )
        assertNull(
            OnboardingWizardPolicy.skipTargetIndex(steps, currentIndex = 2, needsDisplayName = true, isReplay = false)
        )
    }

    @Test
    fun skipTargetIndex_replayReturnsNullToDismiss() {
        val steps = OnboardingWizardPolicy.steps(
            needsDisplayName = false,
            hasIncomingInvite = false,
            isReplay = true
        )
        assertNull(
            OnboardingWizardPolicy.skipTargetIndex(steps, currentIndex = 0, needsDisplayName = false, isReplay = true)
        )
    }

    @Test
    fun firstActionHeadline_formatsByModeAndName() {
        assertEquals(
            "Ready for your next trip?",
            OnboardingWizardPolicy.firstActionHeadline("Alex", isReplay = true)
        )
        assertEquals(
            "You're all set, Alex!",
            OnboardingWizardPolicy.firstActionHeadline("  Alex  ", isReplay = false)
        )
        assertEquals(
            "You're all set!",
            OnboardingWizardPolicy.firstActionHeadline("   ", isReplay = false)
        )
    }
}
