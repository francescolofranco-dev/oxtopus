import XCTest
@testable import OxtopusCore

final class DomainTests: XCTestCase {

    func testBalanceCalculator_simplifyDebtsMinimizesTransfers() {
        let m1 = Member(id: 1, name: "You", isCurrentUser: true)
        let m2 = Member(id: 2, name: "Alex", isCurrentUser: false)
        let m3 = Member(id: 3, name: "Sofia", isCurrentUser: false)
        let members: [Int64: Member] = [1: m1, 2: m2, 3: m3]

        let entries = [
            LedgerEntry(
                id: 1,
                groupId: 1,
                paidByMemberId: 1,
                totalAmountCents: 3000,
                isSettlement: false,
                splits: [
                    LedgerSplit(memberId: 1, owedAmountCents: 1000),
                    LedgerSplit(memberId: 2, owedAmountCents: 1000),
                    LedgerSplit(memberId: 3, owedAmountCents: 1000)
                ]
            ),
            LedgerEntry(
                id: 2,
                groupId: 1,
                paidByMemberId: 2,
                totalAmountCents: 2000,
                isSettlement: false,
                splits: [
                    LedgerSplit(memberId: 2, owedAmountCents: 1000),
                    LedgerSplit(memberId: 3, owedAmountCents: 1000)
                ]
            )
        ]

        let net = BalanceCalculator.computeGroupNetBalances(memberIds: [1, 2, 3], entries: entries)
        XCTAssertEqual(net[1], 2000)
        XCTAssertEqual(net[2], 0)
        XCTAssertEqual(net[3], -2000)

        let simplified = BalanceCalculator.simplifyDebts(netBalances: net, membersById: members, currentUserId: 1)
        XCTAssertEqual(simplified.count, 1)
        XCTAssertEqual(simplified[0].fromMemberId, 3)
        XCTAssertEqual(simplified[0].toMemberId, 1)
        XCTAssertEqual(simplified[0].amountCents, 2000)
        XCTAssertTrue(simplified[0].involvesCurrentUser)
        XCTAssertFalse(simplified[0].currentUserIsPayer)
    }

    func testSplitCalculator_equalExactPercentShares() {
        // Equal with remainder: 1000 / 3 = 333, 333, 334 (non-payer gets extra cent first)
        let eq = SplitCalculator.calculateEqualSplits(totalCents: 1000, participantIds: [1, 2, 3], payerId: 1)
        guard case let .success(eqSplits) = eq else { return XCTFail("Expected success") }
        XCTAssertEqual(eqSplits[1], 333)
        XCTAssertEqual(eqSplits[2], 334)
        XCTAssertEqual(eqSplits[3], 333)

        // Exact mismatch returns error
        let exErr = SplitCalculator.validateAndBuildExactSplits(totalCents: 1000, exactCentsByMember: [1: 500, 2: 400])
        if case .success = exErr { XCTFail("Expected error") }

        // Percent 100% (10_000 bp)
        let pct = SplitCalculator.validateAndBuildPercentSplits(totalCents: 1000, basisPointsByMember: [1: 5000, 2: 5000])
        XCTAssertEqual(pct, .success([1: 500, 2: 500]))

        // Shares 2:1
        let sh = SplitCalculator.validateAndBuildShareSplits(totalCents: 1000, sharesByMember: [1: 2, 2: 1])
        guard case let .success(shSplits) = sh else { return XCTFail("Expected success") }
        XCTAssertEqual(shSplits.values.reduce(0, +), 1000)
        XCTAssertEqual(shSplits[1], 667)
        XCTAssertEqual(shSplits[2], 333)
    }

    func testCurrencyFormatter_formattingAndParsing() {
        XCTAssertEqual(CurrencyFormatter.format(123456, currency: .eur), "€1,234.56")
        XCTAssertEqual(CurrencyFormatter.formatSigned(-500, currency: .usd), "−$5.00")
        XCTAssertEqual(CurrencyFormatter.formatSigned(500, currency: .usd), "+$5.00")
        XCTAssertEqual(CurrencyFormatter.format(125000, currency: .jpy), "¥1,250")
        XCTAssertEqual(CurrencyFormatter.parseInputToCents("12,50", currency: .eur), 1250)
        XCTAssertEqual(CurrencyFormatter.parseInputToCents("45", currency: .usd), 4500)
        XCTAssertEqual(CurrencyFormatter.parseInputToCents("45.5", currency: .usd), 4550)
        XCTAssertEqual(CurrencyFormatter.parseInputToCents("999999999.99", currency: .usd), 99_999_999_999)
        XCTAssertEqual(CurrencyFormatter.parseInputToCents("0", currency: .eur), nil)

        XCTAssertEqual(
            CurrencyFormatter.validateAndParseInput("12.345", currency: .usd),
            .invalid("Use at most 2 decimal places.")
        )
        XCTAssertEqual(
            CurrencyFormatter.validateAndParseInput("999999999999.999", currency: .usd),
            .invalid("Use at most 2 decimal places.")
        )
        XCTAssertNil(CurrencyFormatter.parseInputToCents("1.000", currency: .eur))

        XCTAssertEqual(CurrencyFormatter.parseInputToCents("1000", currency: .jpy), 100_000)
        XCTAssertEqual(
            CurrencyFormatter.validateAndParseInput("100.5", currency: .jpy),
            .invalid("JPY amounts must be whole numbers.")
        )

        if case .invalid = CurrencyFormatter.validateAndParseInput("1000000000", currency: .usd) {
            // expected
        } else {
            XCTFail("Expected amount above max to be invalid")
        }
        XCTAssertNil(CurrencyFormatter.parseInputToCents("99999999999999999999999999", currency: .usd))
    }

    func testExpenseComposerAndProfileHelpers() {
        XCTAssertEqual(ExpenseComposerHelper.inferCategoryIcon(description: "Tapas dinner"), .utensils)
        XCTAssertEqual(ExpenseComposerHelper.inferCategoryIcon(description: "Morning coffee"), .coffee)
        XCTAssertEqual(ExpenseComposerHelper.inferCategoryIcon(description: "Airport taxi"), .car)
        XCTAssertEqual(ExpenseComposerHelper.inferCategoryIcon(description: "Museum ticket"), .plane)

        XCTAssertEqual(
            ExpenseComposerHelper.formatExpenseSavedFeedback(
                isEditing: false,
                description: "  Tapas dinner  ",
                amountCents: 4250,
                currency: .eur
            ),
            ExpenseSavedFeedback(title: "Expense added", subtitle: "Tapas dinner · €42.50")
        )
        XCTAssertEqual(
            ExpenseComposerHelper.formatExpenseSavedFeedback(
                isEditing: true,
                description: "Shinkansen",
                amountCents: 1_400_000,
                currency: .jpy
            ),
            ExpenseSavedFeedback(title: "Expense updated", subtitle: "Shinkansen · ¥14,000")
        )
        XCTAssertEqual(
            ExpenseComposerHelper.formatExpenseSavedFeedback(
                isEditing: false,
                description: "   ",
                amountCents: 1800,
                currency: .usd
            ),
            ExpenseSavedFeedback(title: "Expense added", subtitle: "$18.00")
        )

        XCTAssertNil(ProfileHelper.validateOptionalEmail(""))
        XCTAssertNil(ProfileHelper.validateOptionalEmail("fra@lofrancolabs.dev"))
        XCTAssertNotNil(ProfileHelper.validateOptionalEmail("not-an-email"))

        XCTAssertTrue(ProfileHelper.needsDisplayName(""))
        XCTAssertTrue(ProfileHelper.needsDisplayName("   "))
        XCTAssertTrue(ProfileHelper.needsDisplayName("You"))
        XCTAssertTrue(ProfileHelper.needsDisplayName("you"))
        XCTAssertTrue(ProfileHelper.needsDisplayName(" YOU "))
        XCTAssertFalse(ProfileHelper.needsDisplayName("Alex"))
        XCTAssertFalse(ProfileHelper.needsDisplayName("Youssef"))

        XCTAssertEqual(ProfileHelper.validateDisplayName(""), "Enter your name")
        XCTAssertEqual(ProfileHelper.validateDisplayName("   "), "Enter your name")
        XCTAssertEqual(ProfileHelper.validateDisplayName("You"), "Please choose your own name instead of \"You\"")
        XCTAssertEqual(ProfileHelper.validateDisplayName(" you "), "Please choose your own name instead of \"You\"")
        XCTAssertNil(ProfileHelper.validateDisplayName("Alex"))
        XCTAssertNil(ProfileHelper.validateDisplayName("Youssef"))

        XCTAssertEqual(ProfileHelper.formatCurrentUserLabel("You"), "You")
        XCTAssertEqual(ProfileHelper.formatCurrentUserLabel("you"), "You")
        XCTAssertEqual(ProfileHelper.formatCurrentUserLabel(""), "You")
        XCTAssertEqual(ProfileHelper.formatCurrentUserLabel("   "), "You")
        XCTAssertEqual(ProfileHelper.formatCurrentUserLabel("Alex"), "You (Alex)")
    }

    func testTripDateFormatterAndNameFormatter() {
        XCTAssertEqual(TripNameFormatter.capitalizeWords("weekend in lisbon"), "Weekend In Lisbon")
        XCTAssertEqual(TripDateFormatter.shortMemberName("Alex Morgan"), "Alex M.")
    }

    func testTripAdminRules() {
        let you = Member(id: 1, name: "You", isCurrentUser: true)
        let alex = Member(id: 2, name: "Alex", isCurrentUser: false)
        let summary = GroupSummary(
            id: 1,
            name: "Lisbon",
            icon: .plane,
            colorTheme: .mint,
            members: [you, alex],
            currentUserBalanceCents: 500,
            expenseCount: 1,
            identityMemberId: 1
        )
        let detail = GroupDetailUiModel(
            summary: summary,
            memberBalances: [1: 500, 2: -500],
            suggestedTransfers: [],
            activities: []
        )

        if case .allowed = TripAdminRules.checkCanLeaveTrip(detail: detail) {
            XCTFail("Should block leaving when balance != 0")
        }
        if case .allowed = TripAdminRules.checkCanDeleteTrip(detail: detail) {
            XCTFail("Should block deleting when >1 member")
        }
        if case .allowed = TripAdminRules.checkCanRemoveMember(member: alex, detail: detail) {
            XCTFail("Should block removing member with non-zero balance")
        }

        let multiCurrencySummary = GroupSummary(
            id: 2,
            name: "Multi Currency",
            icon: .plane,
            colorTheme: .mint,
            members: [you, alex],
            currentUserBalanceCents: 0,
            expenseCount: 2,
            identityMemberId: 1
        )
        let multiCurrencyDetail = GroupDetailUiModel(
            summary: multiCurrencySummary,
            memberBalances: [1: 0, 2: 0],
            suggestedTransfers: [],
            activities: [],
            memberBalancesByCurrency: [
                .eur: [1: 5000, 2: -5000],
                .usd: [1: -5000, 2: 5000]
            ]
        )
        if case .allowed = TripAdminRules.checkCanLeaveTrip(detail: multiCurrencyDetail) {
            XCTFail("Should block leaving when multi-currency balances cancel out")
        }
        if case .allowed = TripAdminRules.checkCanRemoveMember(member: alex, detail: multiCurrencyDetail) {
            XCTFail("Should block removing member when multi-currency balances cancel out")
        }
    }

    func testCropGeometryAndCloudSyncModels() {
        let rect = CropGeometry.computeSourceCropRect(
            bitmapWidth: 1000,
            bitmapHeight: 500,
            viewportPx: 200,
            zoom: 1,
            offsetX: 0,
            offsetY: 0
        )
        XCTAssertEqual(rect.width, 500)
        XCTAssertEqual(rect.height, 500)
        XCTAssertEqual(rect.left, 250)

        let trip = CloudTripDoc(
            shareToken: "abc1234567890",
            name: "Rome",
            iconKey: "PLANE",
            colorKey: "MINT",
            currencyCode: "EUR",
            simplifyDebts: true,
            isManuallySettled: false,
            createdAtEpochMs: 1000,
            updatedAtEpochMs: 2000,
            memberUids: ["u1"]
        )
        let decoded = CloudTripDoc.fromDictionary(trip.toDictionary())
        XCTAssertEqual(decoded, trip)
    }

    func testCloudMemberDocToDictionaryOmitsNilClaimedByUid() {
        let unclaimed = CloudMemberDoc(syncKey: "m-1", name: "Alex", claimedByUid: nil)
        let unclaimedDict = unclaimed.toDictionary()
        XCTAssertNil(unclaimedDict["claimedByUid"])

        let claimed = CloudMemberDoc(syncKey: "m-2", name: "Sofia", claimedByUid: "uid-2")
        let claimedDict = claimed.toDictionary()
        XCTAssertEqual(claimedDict["claimedByUid"] as? String, "uid-2")
    }

    func testTripsForProfile() {
        let localSelf = Member(id: 1, name: "Francesco", isCurrentUser: true)
        let friend = Member(id: 2, name: "Alex", isCurrentUser: false)
        let joinedSelf = Member(id: 3, name: "Francesco", isCurrentUser: false)

        let localTrip = GroupSummary(
            id: 10,
            name: "Local Trip",
            icon: .plane,
            colorTheme: .mint,
            members: [localSelf],
            currentUserBalanceCents: 0,
            expenseCount: 1,
            identityMemberId: 1
        )
        let joinedTrip = GroupSummary(
            id: 20,
            name: "Joined Trip",
            icon: .plane,
            colorTheme: .mint,
            members: [friend, joinedSelf],
            currentUserBalanceCents: 1650,
            expenseCount: 1,
            identityMemberId: 3
        )
        let allTrips = [localTrip, joinedTrip]

        let selfTrips = ProfileHelper.tripsForProfile(allTrips: allTrips, memberId: 1, isSelf: true)
        XCTAssertEqual(selfTrips.map(\.id), [10, 20])

        let friendTrips = ProfileHelper.tripsForProfile(allTrips: allTrips, memberId: 2, isSelf: false)
        XCTAssertEqual(friendTrips.map(\.id), [20])
    }

    func testCurrencyConverterAndMultiCurrencyLedger() {
        let table = ExchangeRateTable(
            base: .eur,
            rates: [.eur: 1.0, .usd: 1.10, .gbp: 0.85, .chf: 0.95, .jpy: 160.0],
            date: "2026-12-10",
            isFallback: false
        )
        XCTAssertEqual(CurrencyConverter.convertAmountCents(1100, from: .usd, to: .eur, table: table), 1000)
        XCTAssertEqual(CurrencyConverter.convertAmountCents(1000, from: .eur, to: .jpy, table: table), 160_000)
        XCTAssertEqual(CurrencyConverter.convertAmountCents(160_000, from: .jpy, to: .eur, table: table), 1000)

        let splits: [Int64: Int64] = [1: 3334, 2: 3333, 3: 3333]
        let (jpyTotal, jpySplits) = CurrencyConverter.convertExpenseSplits(
            totalAmountCents: 10_000,
            splits: splits,
            from: .eur,
            to: .jpy,
            table: table
        )
        XCTAssertEqual(jpyTotal, jpySplits.values.reduce(0, +))
        XCTAssertEqual(jpyTotal % 100, 0)

        let you = Member(id: 1, name: "You", isCurrentUser: true)
        let alex = Member(id: 2, name: "Alex", isCurrentUser: false)
        let eurEntry = LedgerEntry(
            id: 1, groupId: 1, paidByMemberId: 1, totalAmountCents: 2000, isSettlement: false,
            splits: [LedgerSplit(memberId: 1, owedAmountCents: 1000), LedgerSplit(memberId: 2, owedAmountCents: 1000)],
            currency: .eur
        )
        let jpyEntry = LedgerEntry(
            id: 2, groupId: 1, paidByMemberId: 2, totalAmountCents: 200_000, isSettlement: false,
            splits: [LedgerSplit(memberId: 1, owedAmountCents: 100_000), LedgerSplit(memberId: 2, owedAmountCents: 100_000)],
            currency: .jpy
        )
        let summary = BalanceCalculator.computeGlobalLedger(
            groupMembers: [1: [1, 2]],
            entriesByGroup: [1: [eurEntry, jpyEntry]],
            membersById: [1: you, 2: alex],
            currentUserId: 1,
            simplifyDebts: true
        )
        let transfers = summary.groupSuggestedTransfers[1] ?? []
        XCTAssertEqual(transfers.count, 2)
        XCTAssertEqual(summary.currentUserGroupBalancesByCurrency[1]?[.eur], 1000)
        XCTAssertEqual(summary.currentUserGroupBalancesByCurrency[1]?[.jpy], -100_000)
    }

    func testReviewPromptPolicy() {
        let t0: Int64 = 1_700_000_000_000
        var state = ReviewPromptState()

        let first = ReviewPromptPolicy.recordPositiveAction(state: state, isSettlement: false, nowEpochMs: t0)
        XCTAssertFalse(first.shouldPrompt)
        state = first.updatedState

        let second = ReviewPromptPolicy.recordPositiveAction(state: state, isSettlement: false, nowEpochMs: t0 + 1_000)
        XCTAssertFalse(second.shouldPrompt)
        state = second.updatedState

        let third = ReviewPromptPolicy.recordPositiveAction(state: state, isSettlement: false, nowEpochMs: t0 + 2_000)
        XCTAssertTrue(third.shouldPrompt)
        XCTAssertEqual(third.updatedState.promptCount, 1)
        state = ReviewPromptPolicy.markDismissed(state: third.updatedState, nowEpochMs: t0 + 3_000)

        let duringCooldown = ReviewPromptPolicy.recordPositiveAction(
            state: state,
            isSettlement: true,
            nowEpochMs: t0 + 3_000 + ReviewPromptPolicy.cooldownMs - 1_000
        )
        XCTAssertFalse(duringCooldown.shouldPrompt)

        let afterCooldown = ReviewPromptPolicy.recordPositiveAction(
            state: duringCooldown.updatedState,
            isSettlement: true,
            nowEpochMs: t0 + 3_000 + ReviewPromptPolicy.cooldownMs
        )
        XCTAssertTrue(afterCooldown.shouldPrompt)
        XCTAssertEqual(afterCooldown.updatedState.promptCount, 2)

        let reviewed = ReviewPromptPolicy.markReviewed(
            state: afterCooldown.updatedState,
            nowEpochMs: t0 + 3_000 + ReviewPromptPolicy.cooldownMs + 1_000
        )
        XCTAssertTrue(reviewed.hasReviewed)
        let afterReview = ReviewPromptPolicy.recordPositiveAction(
            state: reviewed,
            isSettlement: true,
            nowEpochMs: t0 + 10 * ReviewPromptPolicy.cooldownMs
        )
        XCTAssertFalse(afterReview.shouldPrompt)
    }
}
