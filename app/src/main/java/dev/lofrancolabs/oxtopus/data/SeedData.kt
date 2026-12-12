package dev.lofrancolabs.oxtopus.data

object SeedData {

    const val DEFAULT_USER_NAME = "You"

    suspend fun populateIfEmpty(dao: ShareMigoDao) {
        if (dao.memberCount() == 0 || isUntouchedLegacyDemoSeed(dao)) {
            resetToEmptyWorkspace(dao, preservePreferences = false)
        }
    }

    private suspend fun isUntouchedLegacyDemoSeed(dao: ShareMigoDao): Boolean {
        return dao.memberCount() == 6 &&
            dao.groupCount() == 2 &&
            dao.expenseCount() == 5 &&
            dao.getMemberBySyncKey("member-alex") != null &&
            dao.getGroupByShareToken("trip-lisbon") != null &&
            dao.getGroupByShareToken("trip-roommates") != null
    }

    private suspend fun resetToEmptyWorkspace(
        dao: ShareMigoDao,
        preservePreferences: Boolean
    ) {
        val existingPrefs = if (preservePreferences) dao.getPreferences() else null
        val userName = existingPrefs?.userName?.trim()?.ifEmpty { null } ?: DEFAULT_USER_NAME
        val preferences = UserPreferencesEntity(
            id = 1,
            userName = userName,
            currencyCode = existingPrefs?.currencyCode ?: "EUR",
            themeMode = existingPrefs?.themeMode ?: "SYSTEM",
            simplifyDebts = existingPrefs?.simplifyDebts ?: true,
            avatarPhotoPath = existingPrefs?.avatarPhotoPath,
            defaultSplitType = existingPrefs?.defaultSplitType ?: dev.lofrancolabs.oxtopus.model.SplitType.EQUAL.name
        )
        val currentUser = MemberEntity(
            name = preferences.userName,
            isCurrentUser = true,
            avatarColorKey = "SAND"
        )

        dao.resetAndSeed(
            members = listOf(currentUser),
            groups = emptyList(),
            crossRefs = emptyList(),
            expenses = emptyList(),
            splits = emptyList(),
            preferences = preferences
        )
    }
}
