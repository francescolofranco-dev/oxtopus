import XCTest
@testable import OxtopusCore

final class OxtopusLocalStoreTests: XCTestCase {

    func testCreateTripAddExpenseAndSettle() async throws {
        let tempURL = FileManager.default.temporaryDirectory
            .appendingPathComponent("oxtopus_test_\(UUID().uuidString).json")
        defer { try? FileManager.default.removeItem(at: tempURL) }

        let store = OxtopusLocalStore(storageURL: tempURL)
        await store.ensureSeeded()

        var state = await store.buildUiState()
        XCTAssertTrue(state.isLoaded)
        XCTAssertNotNil(state.currentUser)
        XCTAssertTrue(state.groups.isEmpty)

        let groupId = await store.saveGroup(
            groupId: nil,
            name: "Rome Weekend",
            currency: .eur,
            simplifyDebts: true,
            customPhotoPath: nil
        )
        state = await store.buildUiState()
        XCTAssertEqual(state.groups.count, 1)
        XCTAssertEqual(state.groups[0].name, "Rome Weekend")

        let selfId = state.currentUser!.id
        await store.saveExpense(
            expenseId: nil,
            groupId: groupId,
            description: "Gelato",
            totalAmountCents: 1200,
            paidByMemberId: selfId,
            splitType: .equal,
            categoryIconKey: .coffee,
            splitsByMember: [selfId: 1200]
        )

        state = await store.buildUiState()
        XCTAssertEqual(state.groups[0].totalSpentCents, 1200)
        XCTAssertEqual(state.groups[0].expenseCount, 1)

        // Verify disk persistence
        let reloaded = OxtopusLocalStore(storageURL: tempURL)
        let reloadedState = await reloaded.buildUiState()
        XCTAssertEqual(reloadedState.groups.count, 1)
        XCTAssertEqual(reloadedState.groups[0].totalSpentCents, 1200)
    }

    func testImportSharedTripAndApplyRemoteTombstone() async {
        let store = OxtopusLocalStore(storageURL: nil)
        await store.ensureSeeded()

        let shareToken = InviteLinkCodec.generateSecureShareToken()
        let payload = SharedTripPayload(
            shareToken: shareToken,
            groupName: "Alps Ski",
            iconKey: "PLANE",
            colorKey: "MINT",
            currencyCode: "EUR",
            sharedByName: "Alex",
            members: [
                SharedMemberPayload(syncKey: "m-alex", name: "Alex", avatarColorKey: "SAND"),
                SharedMemberPayload(syncKey: "m-sofia", name: "Sofia", avatarColorKey: "MINT")
            ],
            expenses: [
                SharedExpensePayload(
                    syncKey: "exp-1",
                    description: "Ski Pass",
                    totalAmountCents: 10000,
                    paidByMemberSyncKey: "m-alex",
                    splitType: "EQUAL",
                    categoryIconKey: "SUN",
                    isSettlement: false,
                    createdAtEpochMs: 1_700_000_000_000,
                    notes: "",
                    splits: [
                        SharedSplitPayload(memberSyncKey: "m-alex", owedAmountCents: 5000),
                        SharedSplitPayload(memberSyncKey: "m-sofia", owedAmountCents: 5000)
                    ]
                )
            ]
        )

        let groupId = await store.importOrMergeSharedTrip(
            payload: payload,
            claimedMemberSyncKey: "m-sofia",
            newMemberName: nil,
            newMemberColor: .mint
        )
        var state = await store.buildUiState()
        XCTAssertEqual(state.groupDetails[groupId]?.summary.currentUserBalanceCents, -5000)

        // Apply remote snapshot with tombstone deleting exp-1
        let remote = CloudTripSnapshot(
            trip: CloudTripDoc(
                shareToken: shareToken,
                name: "Alps Ski",
                iconKey: "PLANE",
                colorKey: "MINT",
                currencyCode: "EUR",
                simplifyDebts: true,
                isManuallySettled: false,
                createdAtEpochMs: 1_700_000_000_000,
                updatedAtEpochMs: 1_700_000_050_000,
                memberUids: ["uid-1"]
            ),
            members: [
                CloudMemberDoc(syncKey: "m-alex", name: "Alex", avatarColorKey: "SAND"),
                CloudMemberDoc(syncKey: "m-sofia", name: "Sofia", avatarColorKey: "MINT", claimedByUid: "uid-1")
            ],
            expenses: [
                CloudExpenseDoc(
                    syncKey: "exp-1",
                    description: "Ski Pass",
                    totalAmountCents: 10000,
                    paidByMemberSyncKey: "m-alex",
                    splitType: "EQUAL",
                    categoryIconKey: "SUN",
                    isSettlement: false,
                    createdAtEpochMs: 1_700_000_000_000,
                    updatedAtEpochMs: 1_700_000_050_000,
                    deleted: true
                )
            ]
        )

        _ = await store.applyRemoteSnapshot(remote, currentUid: "uid-1", cachedFileExists: { _ in nil })
        state = await store.buildUiState()
        XCTAssertEqual(state.groupDetails[groupId]?.activities.count, 0)
        XCTAssertEqual(state.groupDetails[groupId]?.summary.currentUserBalanceCents, 0)
    }

    func testImportSharedTripTwiceDoesNotDuplicateMember() async {
        let store = OxtopusLocalStore(storageURL: nil)
        await store.ensureSeeded()

        let shareToken = InviteLinkCodec.generateSecureShareToken()
        let firstPayload = SharedTripPayload(
            shareToken: shareToken,
            groupName: "Lisbon Trip",
            iconKey: "PLANE",
            colorKey: "MINT",
            currencyCode: "EUR",
            sharedByName: "Alex",
            members: [
                SharedMemberPayload(syncKey: "m-alex", name: "Alex", avatarColorKey: "SAND")
            ],
            expenses: []
        )

        let firstGroupId = await store.importOrMergeSharedTrip(
            payload: firstPayload,
            claimedMemberSyncKey: nil,
            newMemberName: "Elena",
            newMemberColor: .mint
        )
        var state = await store.buildUiState()
        let initialMemberCount = state.groupDetails[firstGroupId]?.summary.members.count
        let initialIdentityId = state.groupDetails[firstGroupId]?.summary.identityMemberId
        XCTAssertEqual(initialMemberCount, 2)

        // Second join attempt with same shareToken and newMemberName (e.g. second invite link)
        let secondPayload = SharedTripPayload(
            shareToken: shareToken,
            groupName: "Lisbon Trip",
            iconKey: "PLANE",
            colorKey: "MINT",
            currencyCode: "EUR",
            sharedByName: "Marco",
            members: [
                SharedMemberPayload(syncKey: "m-alex", name: "Alex", avatarColorKey: "SAND"),
                SharedMemberPayload(syncKey: "m-marco", name: "Marco", avatarColorKey: "CORAL")
            ],
            expenses: []
        )

        let secondGroupId = await store.importOrMergeSharedTrip(
            payload: secondPayload,
            claimedMemberSyncKey: nil,
            newMemberName: "Elena",
            newMemberColor: .mint
        )
        state = await store.buildUiState()
        XCTAssertEqual(secondGroupId, firstGroupId)
        XCTAssertEqual(state.groupDetails[firstGroupId]?.summary.members.count, initialMemberCount)
        XCTAssertEqual(state.groupDetails[firstGroupId]?.summary.identityMemberId, initialIdentityId)
    }

    func testDefaultThemeModeIsSystem() async {
        XCTAssertEqual(UserPreferences().themeMode, .system)
        XCTAssertEqual(UserPreferencesRecord().themeMode, "SYSTEM")
        XCTAssertEqual(ThemeMode.fromName("SYSTEM"), .system)
        XCTAssertEqual(ThemeMode.fromName("light"), .light)
        XCTAssertEqual(ThemeMode.fromName("dark"), .dark)
        XCTAssertEqual(ThemeMode.fromName(""), .system)
        XCTAssertEqual(ThemeMode.fromName("unknown"), .system)

        let store = OxtopusLocalStore(storageURL: nil)
        await store.ensureSeeded()
        let state = await store.buildUiState()
        XCTAssertEqual(state.preferences.themeMode, .system)
    }
}
