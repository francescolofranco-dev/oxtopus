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

    func testSettleMyPartThenSettleWholeTrip() async {
        let store = OxtopusLocalStore(storageURL: nil)
        await store.ensureSeeded()

        let shareToken = InviteLinkCodec.generateSecureShareToken()
        let payload = SharedTripPayload(
            shareToken: shareToken,
            groupName: "Naples Weekend",
            iconKey: "PLANE",
            colorKey: "MINT",
            currencyCode: "EUR",
            sharedByName: "Alex",
            members: [
                SharedMemberPayload(syncKey: "m-alex", name: "Alex", avatarColorKey: "SAND"),
                SharedMemberPayload(syncKey: "m-bob", name: "Bob", avatarColorKey: "MINT"),
                SharedMemberPayload(syncKey: "m-carol", name: "Carol", avatarColorKey: "SKY")
            ],
            expenses: [
                SharedExpensePayload(
                    syncKey: "exp-dinner",
                    description: "Pizza",
                    totalAmountCents: 9000,
                    paidByMemberSyncKey: "m-bob",
                    splitType: "EQUAL",
                    categoryIconKey: "UTENSILS",
                    isSettlement: false,
                    createdAtEpochMs: 1_700_000_000_000,
                    notes: "",
                    splits: [
                        SharedSplitPayload(memberSyncKey: "m-alex", owedAmountCents: 3000),
                        SharedSplitPayload(memberSyncKey: "m-bob", owedAmountCents: 3000),
                        SharedSplitPayload(memberSyncKey: "m-carol", owedAmountCents: 3000)
                    ]
                )
            ]
        )

        let groupId = await store.importOrMergeSharedTrip(
            payload: payload,
            claimedMemberSyncKey: "m-alex",
            newMemberName: nil,
            newMemberColor: .sand
        )

        var detail = await store.buildUiState().groupDetails[groupId]!
        XCTAssertFalse(detail.summary.isSettled)
        let myTransfers = detail.suggestedTransfers.filter { $0.involvesCurrentUser }
        XCTAssertEqual(myTransfers.count, 1)
        XCTAssertEqual(myTransfers[0].amountCents, 3000)

        // 1. Settle my part: my balance becomes 0, Carol still owes Bob so trip stays open
        let myIds = await store.recordSettlements(
            groupId: groupId,
            transfers: myTransfers,
            description: "Settled up",
            notes: "Settled outside Oxtopus",
            markTripSettled: false
        )
        XCTAssertEqual(myIds.count, 1)

        detail = await store.buildUiState().groupDetails[groupId]!
        XCTAssertFalse(detail.summary.isSettled)
        XCTAssertEqual(detail.summary.currentUserBalanceCents, 0)
        XCTAssertTrue(detail.suggestedTransfers.filter { $0.involvesCurrentUser }.isEmpty)
        XCTAssertEqual(detail.suggestedTransfers.count, 1)

        // 2. Settle whole trip: closes remaining transfer and marks trip settled
        let wholeIds = await store.recordSettlements(
            groupId: groupId,
            transfers: detail.suggestedTransfers,
            description: "Trip settlement",
            notes: "All remaining payments sorted out outside Oxtopus",
            markTripSettled: true
        )
        XCTAssertEqual(wholeIds.count, 1)

        detail = await store.buildUiState().groupDetails[groupId]!
        XCTAssertTrue(detail.summary.isSettled)
        XCTAssertTrue(detail.suggestedTransfers.isEmpty)
    }

    func testNotificationPreferencesAndLegacyDecoding() async throws {
        let allEnabled = NotificationPreferences.allEnabled
        XCTAssertEqual(allEnabled.enabledCount, NotificationEventType.allCases.count)
        XCTAssertEqual(allEnabled.toWireDictionary()["expense_added"], true)

        let updated = allEnabled.withEvent(.expenseUpdated, enabled: false)
        XCTAssertFalse(updated.isEnabled(.expenseUpdated))
        XCTAssertEqual(updated.enabledCount, NotificationEventType.allCases.count - 1)
        XCTAssertEqual(updated.toWireDictionary()["expense_updated"], false)

        let legacyJson = """
        {
          "userName": "Alex",
          "userEmail": "alex@example.com",
          "currencyCode": "EUR",
          "themeMode": "SYSTEM",
          "simplifyDebts": true,
          "defaultSplitType": "EQUAL",
          "pushNotificationsEnabled": true,
          "emailNotificationsEnabled": false
        }
        """
        let decoded = try JSONDecoder().decode(
            UserPreferencesRecord.self,
            from: Data(legacyJson.utf8)
        )
        XCTAssertEqual(decoded.userName, "Alex")
        XCTAssertFalse(decoded.emailNotificationsEnabled)
        XCTAssertEqual(decoded.pushNotificationPreferences, .allEnabled)
        XCTAssertEqual(decoded.emailNotificationPreferences, .allEnabled)

        let profileDict = CloudUserProfile(
            uid: "uid-1",
            displayName: "Alex",
            email: "alex@example.com",
            pushNotificationPreferences: updated.toWireDictionary(),
            emailNotificationPreferences: ["expense_added": false]
        ).toDictionary()
        let pushMap = profileDict["pushNotificationPreferences"] as? [String: Bool]
        let emailMap = profileDict["emailNotificationPreferences"] as? [String: Bool]
        XCTAssertEqual(pushMap?["expense_updated"], false)
        XCTAssertEqual(emailMap?["expense_added"], false)
    }

    func testActivityLogRecordsAllTripEventsAndMergesRemoteWithoutDuplicates() async throws {
        let store = OxtopusLocalStore(storageURL: nil)
        await store.ensureSeeded()
        await store.updatePreferences(UserPreferences(userName: "Francesco"))

        let groupId = await store.saveGroup(
            groupId: nil,
            name: "Rome",
            currency: .eur,
            simplifyDebts: true,
            customPhotoPath: nil
        )
        // Update trip name + toggle simplify debts
        await store.saveGroup(
            groupId: groupId,
            name: "Rome Weekend",
            currency: .eur,
            simplifyDebts: true,
            customPhotoPath: nil
        )
        await store.toggleTripSimplifyDebts(groupId: groupId, enabled: false)

        let selfId = (await store.buildUiState()).currentUser!.id
        let expId = await store.saveExpense(
            expenseId: nil,
            groupId: groupId,
            description: "Pasta",
            totalAmountCents: 2400,
            paidByMemberId: selfId,
            splitType: .equal,
            categoryIconKey: .utensils,
            splitsByMember: [selfId: 2400]
        )
        // Edit expense amount and description
        await store.saveExpense(
            expenseId: expId,
            groupId: groupId,
            description: "Trattoria Dinner",
            totalAmountCents: 3600,
            paidByMemberId: selfId,
            splitType: .equal,
            categoryIconKey: .utensils,
            splitsByMember: [selfId: 3600],
            notes: "With wine"
        )
        // Settle & reopen
        await store.setTripManuallySettled(groupId: groupId, settled: true)
        await store.setTripManuallySettled(groupId: groupId, settled: false)
        // Delete expense
        await store.deleteExpense(expenseId: expId)

        var detail = await store.buildUiState().groupDetails[groupId]!
        let types = detail.activityLogs.map(\.eventType)
        XCTAssertTrue(types.contains(.tripCreated))
        XCTAssertTrue(types.contains(.tripUpdated))
        XCTAssertTrue(types.contains(.expenseAdded))
        XCTAssertTrue(types.contains(.expenseUpdated))
        XCTAssertTrue(types.contains(.tripSettled))
        XCTAssertTrue(types.contains(.tripReopened))
        XCTAssertTrue(types.contains(.expenseDeleted))

        let updateLog = detail.activityLogs.first { $0.eventType == .expenseUpdated }
        XCTAssertNotNil(updateLog)
        XCTAssertTrue(updateLog!.detail.contains("Renamed from \"Pasta\""))
        XCTAssertTrue(updateLog!.detail.contains("€24.00 → €36.00"))
        XCTAssertEqual(updateLog!.headline, "You updated \"Trattoria Dinner\"")
        XCTAssertNil(updateLog!.relatedExpenseId) // expense was subsequently deleted

        // Merge remote activity log twice and ensure no duplication
        let group = await store.getGroupRecord(id: groupId)!
        let remoteLog = CloudActivityLogDoc(
            syncKey: "join_uid2_1234",
            eventType: "member_joined",
            actorMemberSyncKey: "m-elena",
            actorUid: "uid2",
            actorName: "Elena",
            title: "Elena",
            detail: "Joined via invite link",
            createdAtEpochMs: Int64(Date().timeIntervalSince1970 * 1000.0) + 5000
        )
        let remoteSnapshot = CloudTripSnapshot(
            trip: CloudTripDoc(
                shareToken: group.shareToken,
                name: group.name,
                iconKey: group.iconKey,
                colorKey: group.colorKey,
                currencyCode: group.currencyCode,
                simplifyDebts: group.simplifyDebts,
                isManuallySettled: group.isManuallySettled,
                createdAtEpochMs: group.createdAtEpochMs,
                updatedAtEpochMs: group.updatedAtEpochMs + 5000,
                memberUids: ["uid1", "uid2"]
            ),
            members: [
                CloudMemberDoc(syncKey: "m-elena", name: "Elena", avatarColorKey: "MINT", claimedByUid: "uid2")
            ],
            expenses: [],
            activityLogs: [remoteLog]
        )
        _ = await store.applyRemoteSnapshot(remoteSnapshot, currentUid: "uid1", cachedFileExists: { _ in nil })
        _ = await store.applyRemoteSnapshot(remoteSnapshot, currentUid: "uid1", cachedFileExists: { _ in nil })

        detail = await store.buildUiState().groupDetails[groupId]!
        let joinLogs = detail.activityLogs.filter { $0.syncKey == "join_uid2_1234" }
        XCTAssertEqual(joinLogs.count, 1)
        XCTAssertEqual(joinLogs[0].headline, "Elena joined the trip")

        // Verify filter categories
        XCTAssertEqual(TripActivityLogHelper.filterLogs(detail.activityLogs, filter: .people).count, 1)
        XCTAssertEqual(TripActivityLogHelper.filterLogs(detail.activityLogs, filter: .expenses).count, 3)

        // Verify CloudActivityLogDoc round-trip
        let parsedRemote = CloudActivityLogDoc.fromDictionary(remoteLog.toDictionary())
        XCTAssertEqual(parsedRemote, remoteLog)
        XCTAssertNil(CloudActivityLogDoc.fromDictionary(["title": "missing eventType"], fallbackSyncKey: "k1"))

        // Verify legacy snapshot JSON without activityLogs decodes cleanly
        let legacySnapshotJson = """
        {
          "nextMemberId": 2,
          "nextGroupId": 2,
          "nextExpenseId": 1,
          "members": [],
          "groups": [],
          "expenses": [],
          "preferences": {}
        }
        """
        let decodedSnapshot = try JSONDecoder().decode(OxtopusDatabaseSnapshot.self, from: Data(legacySnapshotJson.utf8))
        XCTAssertTrue(decodedSnapshot.activityLogs.isEmpty)
        XCTAssertEqual(decodedSnapshot.nextActivityLogId, 1)
    }

    func testApplyRemoteSnapshotWithEmptyMembersPreservesExistingLocalMembers() async {
        let store = OxtopusLocalStore(storageURL: nil)
        await store.ensureSeeded()
        await store.updatePreferences(UserPreferences(userName: "Francesco"))

        let payload = SharedTripPayload(
            shareToken: "tripEmptyMembers1",
            groupName: "Valencia",
            iconKey: "PLANE",
            colorKey: "MINT",
            currencyCode: "EUR",
            sharedByName: "Daniel",
            members: [
                SharedMemberPayload(syncKey: "m-daniel", name: "Daniel", avatarColorKey: "MINT")
            ],
            expenses: []
        )
        let groupId = await store.importOrMergeSharedTrip(
            payload: payload,
            claimedMemberSyncKey: nil,
            newMemberName: "Francesco",
            newMemberColor: .mint
        )

        var membersBefore = await store.getMembersForGroup(groupId: groupId)
        XCTAssertEqual(Set(membersBefore.map(\.name)), Set(["Daniel", "Francesco"]))

        let group = await store.getGroupRecord(id: groupId)!
        // Remote snapshot with empty members must preserve existing local members
        let emptyMembersSnapshot = CloudTripSnapshot(
            trip: CloudTripDoc(
                shareToken: group.shareToken,
                name: group.name,
                iconKey: group.iconKey,
                colorKey: group.colorKey,
                currencyCode: group.currencyCode,
                simplifyDebts: group.simplifyDebts,
                isManuallySettled: group.isManuallySettled,
                createdAtEpochMs: group.createdAtEpochMs,
                updatedAtEpochMs: group.updatedAtEpochMs + 1000,
                memberUids: ["uid-daniel", "uid-francesco"]
            ),
            members: [],
            expenses: [],
            activityLogs: []
        )
        _ = await store.applyRemoteSnapshot(emptyMembersSnapshot, currentUid: "uid-francesco", cachedFileExists: { _ in nil })

        membersBefore = await store.getMembersForGroup(groupId: groupId)
        XCTAssertEqual(Set(membersBefore.map(\.name)), Set(["Daniel", "Francesco"]))

        // Non-empty remote members remains authoritative (syncs additions/removals)
        let authoritativeSnapshot = CloudTripSnapshot(
            trip: emptyMembersSnapshot.trip,
            members: [
                CloudMemberDoc(syncKey: "m-daniel", name: "Daniel", avatarColorKey: "MINT", claimedByUid: "uid-daniel"),
                CloudMemberDoc(syncKey: "m-elena", name: "Elena", avatarColorKey: "SAND", claimedByUid: "uid-elena")
            ],
            expenses: [],
            activityLogs: []
        )
        _ = await store.applyRemoteSnapshot(authoritativeSnapshot, currentUid: "uid-francesco", cachedFileExists: { _ in nil })
        let membersAfter = await store.getMembersForGroup(groupId: groupId)
        XCTAssertEqual(Set(membersAfter.map(\.name)), Set(["Daniel", "Elena", "Francesco"]))
    }

    func testApplyRemoteSnapshotExcludesLeftTripMemberWhilePreservingExpenses() async throws {
        let tempURL = FileManager.default.temporaryDirectory
            .appendingPathComponent("oxtopus_test_\(UUID().uuidString).json")
        defer { try? FileManager.default.removeItem(at: tempURL) }

        let store = OxtopusLocalStore(storageURL: tempURL)
        await store.ensureSeeded()

        let twoMemberSnapshot = CloudTripSnapshot(
            trip: CloudTripDoc(
                shareToken: "tok-leave-sync-123",
                name: "Rome",
                iconKey: "PLANE",
                colorKey: "MINT",
                currencyCode: "EUR",
                simplifyDebts: true,
                isManuallySettled: false,
                createdAtEpochMs: 1_700_000_000_000,
                updatedAtEpochMs: 1_700_000_010_000,
                memberUids: ["uid-1", "uid-2"]
            ),
            members: [
                CloudMemberDoc(syncKey: "m-1", name: "Alex", avatarColorKey: "MINT", claimedByUid: "uid-1"),
                CloudMemberDoc(syncKey: "m-2", name: "Elena", avatarColorKey: "SAND", claimedByUid: "uid-2")
            ],
            expenses: [
                CloudExpenseDoc(
                    syncKey: "exp-1",
                    description: "Gelato",
                    totalAmountCents: 1000,
                    paidByMemberSyncKey: "m-2",
                    splitType: "EQUAL",
                    categoryIconKey: "RECEIPT",
                    isSettlement: false,
                    createdAtEpochMs: 1_700_000_005_000,
                    updatedAtEpochMs: 1_700_000_005_000,
                    notes: "",
                    splits: [
                        CloudSplitDoc(memberSyncKey: "m-1", owedAmountCents: 500),
                        CloudSplitDoc(memberSyncKey: "m-2", owedAmountCents: 500)
                    ]
                ),
                CloudExpenseDoc(
                    syncKey: "settle-1",
                    description: "Settlement",
                    totalAmountCents: 500,
                    paidByMemberSyncKey: "m-1",
                    splitType: "EXACT",
                    categoryIconKey: "CHECK",
                    isSettlement: true,
                    createdAtEpochMs: 1_700_000_006_000,
                    updatedAtEpochMs: 1_700_000_006_000,
                    notes: "",
                    splits: [
                        CloudSplitDoc(memberSyncKey: "m-2", owedAmountCents: 500)
                    ]
                )
            ],
            activityLogs: []
        )
        _ = await store.applyRemoteSnapshot(twoMemberSnapshot, currentUid: "uid-1", cachedFileExists: { _ in nil })

        let groupRecord = await store.getGroupRecord(shareToken: "tok-leave-sync-123")
        let groupId = try XCTUnwrap(groupRecord?.id)
        var detail = await store.buildUiState().groupDetails[groupId]!
        XCTAssertEqual(detail.summary.members.count, 2)
        XCTAssertEqual(detail.activities.count, 2)

        // Now Elena leaves the trip while keeping her historical expense records
        let afterLeaveSnapshot = CloudTripSnapshot(
            trip: CloudTripDoc(
                shareToken: "tok-leave-sync-123",
                name: "Rome",
                iconKey: "PLANE",
                colorKey: "MINT",
                currencyCode: "EUR",
                simplifyDebts: true,
                isManuallySettled: false,
                createdAtEpochMs: 1_700_000_000_000,
                updatedAtEpochMs: 1_700_000_020_000,
                memberUids: ["uid-1"]
            ),
            members: [
                CloudMemberDoc(syncKey: "m-1", name: "Alex", avatarColorKey: "MINT", claimedByUid: "uid-1"),
                CloudMemberDoc(syncKey: "m-2", name: "Elena", avatarColorKey: "SAND", claimedByUid: nil, leftTrip: true)
            ],
            expenses: twoMemberSnapshot.expenses,
            activityLogs: []
        )
        _ = await store.applyRemoteSnapshot(afterLeaveSnapshot, currentUid: "uid-1", cachedFileExists: { _ in nil })

        detail = await store.buildUiState().groupDetails[groupId]!
        XCTAssertEqual(detail.summary.members.map(\.name), ["Alex"])
        XCTAssertEqual(detail.activities.count, 2)
        XCTAssertEqual(detail.summary.currentUserBalanceCents, 0)
    }
}
