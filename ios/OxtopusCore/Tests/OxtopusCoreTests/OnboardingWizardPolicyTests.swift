import XCTest
@testable import OxtopusCore

final class OnboardingWizardPolicyTests: XCTestCase {

    func testSteps_firstRunWithoutInvite_includesAllFourSteps() {
        let steps = OnboardingWizardPolicy.steps(
            needsDisplayName: true,
            hasIncomingInvite: false,
            isReplay: false
        )
        XCTAssertEqual(steps, [.welcome, .howItWorks, .yourName, .firstAction])
    }

    func testSteps_firstRunWithIncomingInvite_omitsFirstAction() {
        let steps = OnboardingWizardPolicy.steps(
            needsDisplayName: true,
            hasIncomingInvite: true,
            isReplay: false
        )
        XCTAssertEqual(steps, [.welcome, .howItWorks, .yourName])
    }

    func testSteps_replay_omitsYourName() {
        let steps = OnboardingWizardPolicy.steps(
            needsDisplayName: true,
            hasIncomingInvite: true,
            isReplay: true
        )
        XCTAssertEqual(steps, [.welcome, .howItWorks, .firstAction])
    }

    func testSteps_existingUserNotReplay_omitsYourName() {
        let steps = OnboardingWizardPolicy.steps(
            needsDisplayName: false,
            hasIncomingInvite: false,
            isReplay: false
        )
        XCTAssertEqual(steps, [.welcome, .howItWorks, .firstAction])
    }

    func testCanSkipFrom_firstRun_onlyBeforeNameStep() {
        XCTAssertTrue(OnboardingWizardPolicy.canSkipFrom(step: .welcome, needsDisplayName: true, isReplay: false))
        XCTAssertTrue(OnboardingWizardPolicy.canSkipFrom(step: .howItWorks, needsDisplayName: true, isReplay: false))
        XCTAssertFalse(OnboardingWizardPolicy.canSkipFrom(step: .yourName, needsDisplayName: true, isReplay: false))
        XCTAssertFalse(OnboardingWizardPolicy.canSkipFrom(step: .firstAction, needsDisplayName: true, isReplay: false))
    }

    func testCanSkipFrom_replay_allowedExceptFinalStep() {
        XCTAssertTrue(OnboardingWizardPolicy.canSkipFrom(step: .welcome, needsDisplayName: false, isReplay: true))
        XCTAssertTrue(OnboardingWizardPolicy.canSkipFrom(step: .howItWorks, needsDisplayName: false, isReplay: true))
        XCTAssertFalse(OnboardingWizardPolicy.canSkipFrom(step: .firstAction, needsDisplayName: false, isReplay: true))
    }

    func testSkipTargetIndex_firstRunJumpsToYourName() {
        let steps = OnboardingWizardPolicy.steps(
            needsDisplayName: true,
            hasIncomingInvite: false,
            isReplay: false
        )
        XCTAssertEqual(
            OnboardingWizardPolicy.skipTargetIndex(steps: steps, currentIndex: 0, needsDisplayName: true, isReplay: false),
            2
        )
        XCTAssertEqual(
            OnboardingWizardPolicy.skipTargetIndex(steps: steps, currentIndex: 1, needsDisplayName: true, isReplay: false),
            2
        )
        XCTAssertNil(
            OnboardingWizardPolicy.skipTargetIndex(steps: steps, currentIndex: 2, needsDisplayName: true, isReplay: false)
        )
    }

    func testSkipTargetIndex_replayReturnsNullToDismiss() {
        let steps = OnboardingWizardPolicy.steps(
            needsDisplayName: false,
            hasIncomingInvite: false,
            isReplay: true
        )
        XCTAssertNil(
            OnboardingWizardPolicy.skipTargetIndex(steps: steps, currentIndex: 0, needsDisplayName: false, isReplay: true)
        )
    }

    func testFirstActionHeadline_formatsByModeAndName() {
        XCTAssertEqual(
            OnboardingWizardPolicy.firstActionHeadline(displayName: "Alex", isReplay: true),
            "Ready for your next trip?"
        )
        XCTAssertEqual(
            OnboardingWizardPolicy.firstActionHeadline(displayName: "  Alex  ", isReplay: false),
            "You're all set, Alex!"
        )
        XCTAssertEqual(
            OnboardingWizardPolicy.firstActionHeadline(displayName: "   ", isReplay: false),
            "You're all set!"
        )
    }
}
