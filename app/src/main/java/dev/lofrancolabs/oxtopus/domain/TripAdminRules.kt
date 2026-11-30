package dev.lofrancolabs.oxtopus.domain

import dev.lofrancolabs.oxtopus.model.GroupDetailUiModel
import dev.lofrancolabs.oxtopus.model.Member

sealed class MemberRemovalCheck {
    data object Allowed : MemberRemovalCheck()
    data class Blocked(val reason: String) : MemberRemovalCheck()
}

object TripAdminRules {

    fun canDeleteTrip(memberCount: Int): Boolean = memberCount <= 1

    fun checkCanRemoveMember(member: Member, detail: GroupDetailUiModel): MemberRemovalCheck {
        if (member.id == detail.summary.identityMemberId) {
            return MemberRemovalCheck.Blocked("You cannot remove yourself from the trip.")
        }

        val balance = detail.memberBalances[member.id] ?: 0L
        if (balance != 0L) {
            val formatted = CurrencyFormatter.formatSigned(balance, detail.summary.currency)
            return MemberRemovalCheck.Blocked(
                "${member.firstName} still has an unsettled balance ($formatted) in this trip. Settle up or edit their expenses first."
            )
        }

        val hasExpenses = detail.activities.any { activity ->
            activity.paidByMemberId == member.id || activity.shares.any { it.member.id == member.id }
        }
        if (hasExpenses) {
            return MemberRemovalCheck.Blocked(
                "${member.firstName} is part of recorded expenses in this trip. Edit or delete those expenses before removing them."
            )
        }

        return MemberRemovalCheck.Allowed
    }
}
