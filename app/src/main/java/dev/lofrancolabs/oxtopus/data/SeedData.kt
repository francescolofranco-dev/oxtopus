package dev.lofrancolabs.oxtopus.data

object SeedData {

    suspend fun populateIfEmpty(dao: ShareMigoDao) {
        if (dao.memberCount() > 0) return
        populateDemoData(dao)
    }

    suspend fun populateDemoData(dao: ShareMigoDao, nowMs: Long = System.currentTimeMillis()) {
        val hour = 3_600_000L

        val members = listOf(
            MemberEntity(id = 1L, name = "Alex Morgan", isCurrentUser = true, avatarColorKey = "SAND", syncKey = "member-alex"),
            MemberEntity(id = 2L, name = "Sofia Silva", isCurrentUser = false, avatarColorKey = "MINT", syncKey = "member-sofia"),
            MemberEntity(id = 3L, name = "Liam Chen", isCurrentUser = false, avatarColorKey = "SKY", syncKey = "member-liam"),
            MemberEntity(id = 4L, name = "Maya Patel", isCurrentUser = false, avatarColorKey = "LILAC", syncKey = "member-maya"),
            MemberEntity(id = 5L, name = "Jordan Lee", isCurrentUser = false, avatarColorKey = "CORAL", syncKey = "member-jordan"),
            MemberEntity(id = 6L, name = "Sam Rivera", isCurrentUser = false, avatarColorKey = "SAND", syncKey = "member-sam")
        )

        val groups = listOf(
            ExpenseGroupEntity(
                id = 1L,
                name = "Weekend in Lisbon",
                iconKey = "PLANE",
                colorKey = "SAND",
                createdAtEpochMs = nowMs - 72 * hour,
                shareToken = "trip-lisbon",
                identityMemberId = 1L
            ),
            ExpenseGroupEntity(
                id = 2L,
                name = "Roommates",
                iconKey = "HOME",
                colorKey = "LILAC",
                createdAtEpochMs = nowMs - 60 * hour,
                shareToken = "trip-roommates",
                identityMemberId = 1L
            )
        )

        val crossRefs = listOf(
            // Weekend in Lisbon (4 friends)
            GroupMemberCrossRef(groupId = 1L, memberId = 1L),
            GroupMemberCrossRef(groupId = 1L, memberId = 2L),
            GroupMemberCrossRef(groupId = 1L, memberId = 3L),
            GroupMemberCrossRef(groupId = 1L, memberId = 4L),
            // Roommates (3 friends)
            GroupMemberCrossRef(groupId = 2L, memberId = 1L),
            GroupMemberCrossRef(groupId = 2L, memberId = 5L),
            GroupMemberCrossRef(groupId = 2L, memberId = 6L)
        )

        // Expenses ordered chronologically; newest 3 match the HTML template's Recent activity:
        // 1) Dinner at the beach (+€36.00)
        // 2) Groceries (−€13.00)
        // 3) Coffee & pastries (−€4.00)
        // Plus older realistic expenses so Lisbon = +€82.00 and Roommates = −€33.50 (Net = +€48.50).
        val expenses = listOf(
            ExpenseEntity(
                id = 1L,
                groupId = 1L,
                description = "Dinner at the beach",
                totalAmountCents = 4800L,
                paidByMemberId = 1L,
                splitType = "EQUAL",
                categoryIconKey = "RECEIPT",
                isSettlement = false,
                createdAtEpochMs = nowMs - 1 * hour,
                notes = "Seafood grill by the waterfront",
                syncKey = "exp-1"
            ),
            ExpenseEntity(
                id = 2L,
                groupId = 2L,
                description = "Groceries",
                totalAmountCents = 3900L,
                paidByMemberId = 5L,
                splitType = "EQUAL",
                categoryIconKey = "RECEIPT",
                isSettlement = false,
                createdAtEpochMs = nowMs - 3 * hour,
                notes = "Weekly supermarket run",
                syncKey = "exp-2"
            ),
            ExpenseEntity(
                id = 3L,
                groupId = 1L,
                description = "Coffee & pastries",
                totalAmountCents = 1600L,
                paidByMemberId = 2L,
                splitType = "EQUAL",
                categoryIconKey = "COFFEE",
                isSettlement = false,
                createdAtEpochMs = nowMs - 6 * hour,
                notes = "Pastéis de nata in Belém",
                syncKey = "exp-3"
            ),
            ExpenseEntity(
                id = 4L,
                groupId = 1L,
                description = "Surf lessons & boards",
                totalAmountCents = 7500L,
                paidByMemberId = 1L,
                splitType = "EQUAL",
                categoryIconKey = "PLANE",
                isSettlement = false,
                createdAtEpochMs = nowMs - 24 * hour,
                notes = "3-person session (Alex, Sofia, Liam)",
                syncKey = "exp-4"
            ),
            ExpenseEntity(
                id = 5L,
                groupId = 2L,
                description = "Wi-Fi & electricity",
                totalAmountCents = 6150L,
                paidByMemberId = 6L,
                splitType = "EQUAL",
                categoryIconKey = "HOME",
                isSettlement = false,
                createdAtEpochMs = nowMs - 48 * hour,
                notes = "Monthly apartment utilities",
                syncKey = "exp-5"
            )
        )

        val splits = listOf(
            // #1 Dinner at the beach (€48.00 / 4 = €12.00 each) -> Alex +€36.00
            ExpenseSplitEntity(1L, 1L, 1200L),
            ExpenseSplitEntity(1L, 2L, 1200L),
            ExpenseSplitEntity(1L, 3L, 1200L),
            ExpenseSplitEntity(1L, 4L, 1200L),

            // #2 Groceries (€39.00 / 3 = €13.00 each) -> Alex −€13.00
            ExpenseSplitEntity(2L, 1L, 1300L),
            ExpenseSplitEntity(2L, 5L, 1300L),
            ExpenseSplitEntity(2L, 6L, 1300L),

            // #3 Coffee & pastries (€16.00 / 4 = €4.00 each) -> Alex −€4.00
            ExpenseSplitEntity(3L, 1L, 400L),
            ExpenseSplitEntity(3L, 2L, 400L),
            ExpenseSplitEntity(3L, 3L, 400L),
            ExpenseSplitEntity(3L, 4L, 400L),

            // #4 Surf lessons (€75.00 / 3 = €25.00 each) -> Alex +€50.00
            ExpenseSplitEntity(4L, 1L, 2500L),
            ExpenseSplitEntity(4L, 2L, 2500L),
            ExpenseSplitEntity(4L, 3L, 2500L),

            // #5 Wi-Fi & electricity (€61.50 / 3 = €20.50 each) -> Alex −€20.50
            ExpenseSplitEntity(5L, 1L, 2050L),
            ExpenseSplitEntity(5L, 5L, 2050L),
            ExpenseSplitEntity(5L, 6L, 2050L)
        )

        val preferences = UserPreferencesEntity(
            id = 1,
            userName = "Alex Morgan",
            currencyCode = "EUR",
            themeMode = "LIGHT",
            simplifyDebts = true
        )

        dao.resetAndSeed(
            members = members,
            groups = groups,
            crossRefs = crossRefs,
            expenses = expenses,
            splits = splits,
            preferences = preferences
        )
    }
}
