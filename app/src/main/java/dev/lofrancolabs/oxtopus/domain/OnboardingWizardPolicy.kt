package dev.lofrancolabs.oxtopus.domain

enum class OnboardingWizardStep {
    WELCOME,
    HOW_IT_WORKS,
    YOUR_NAME,
    FIRST_ACTION
}

enum class OnboardingCompletionAction {
    CREATE_TRIP,
    JOIN_VIA_LINK,
    EXPLORE
}

object OnboardingWizardPolicy {

    fun steps(
        needsDisplayName: Boolean,
        hasIncomingInvite: Boolean,
        isReplay: Boolean
    ): List<OnboardingWizardStep> = when {
        isReplay -> listOf(
            OnboardingWizardStep.WELCOME,
            OnboardingWizardStep.HOW_IT_WORKS,
            OnboardingWizardStep.FIRST_ACTION
        )
        needsDisplayName && hasIncomingInvite -> listOf(
            OnboardingWizardStep.WELCOME,
            OnboardingWizardStep.HOW_IT_WORKS,
            OnboardingWizardStep.YOUR_NAME
        )
        needsDisplayName -> listOf(
            OnboardingWizardStep.WELCOME,
            OnboardingWizardStep.HOW_IT_WORKS,
            OnboardingWizardStep.YOUR_NAME,
            OnboardingWizardStep.FIRST_ACTION
        )
        else -> listOf(
            OnboardingWizardStep.WELCOME,
            OnboardingWizardStep.HOW_IT_WORKS,
            OnboardingWizardStep.FIRST_ACTION
        )
    }

    fun canSkipFrom(
        step: OnboardingWizardStep,
        needsDisplayName: Boolean,
        isReplay: Boolean
    ): Boolean = when {
        isReplay -> step != OnboardingWizardStep.FIRST_ACTION
        needsDisplayName -> step == OnboardingWizardStep.WELCOME || step == OnboardingWizardStep.HOW_IT_WORKS
        else -> step != OnboardingWizardStep.FIRST_ACTION
    }

    fun skipTargetIndex(
        steps: List<OnboardingWizardStep>,
        currentIndex: Int,
        needsDisplayName: Boolean,
        isReplay: Boolean
    ): Int? {
        if (isReplay || !needsDisplayName) return null
        val nameIndex = steps.indexOf(OnboardingWizardStep.YOUR_NAME)
        return if (nameIndex > currentIndex) nameIndex else null
    }

    fun firstActionHeadline(
        displayName: String,
        isReplay: Boolean
    ): String {
        if (isReplay) return "Ready for your next trip?"
        val trimmed = displayName.trim()
        return if (trimmed.isNotEmpty()) {
            "You're all set, $trimmed!"
        } else {
            "You're all set!"
        }
    }
}
