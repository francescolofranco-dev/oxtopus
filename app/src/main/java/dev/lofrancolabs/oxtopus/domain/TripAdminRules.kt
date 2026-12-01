package dev.lofrancolabs.oxtopus.domain

import dev.lofrancolabs.oxtopus.model.GroupDetailUiModel
import dev.lofrancolabs.oxtopus.model.Member

sealed class MemberRemovalCheck {
    data object Allowed : MemberRemovalCheck()
    data class Blocked(val reason: String) : MemberRemovalCheck()
}

sealed class TripActionCheck {
    data object Allowed : TripActionCheck()
    data class Blocked(val reason: String) : TripActionCheck()
}

object TripAdminRules {

    fun canDeleteTrip(memberCount: Int): Boolean = memberCount <= 1

    fun checkCanLeaveTrip(detail: GroupDetailUiModel): TripActionCheck {
        if (detail.summary.members.size <= 1) {
            return TripActionCheck.Blocked(
                "You're the only person in this trip. Use Delete trip below to remove it."
            )
        }

        val selfBalance = detail.memberBalances[detail.summary.identityMemberId] ?: 0L
        if (selfBalance != 0L) {
            val formatted = CurrencyFormatter.formatSigned(selfBalance, detail.summary.currency)
            return TripActionCheck.Blocked(
                "You still have an unsettled balance ($formatted) in this trip. Settle up before leaving."
            )
        }

        return TripActionCheck.Allowed
    }

    fun checkCanDeleteTrip(detail: GroupDetailUiModel): TripActionCheck {
        return if (canDeleteTrip(detail.summary.members.size)) {
            TripActionCheck.Allowed
        } else {
            TripActionCheck.Blocked(
                "Only solo trips can be deleted while other people are in the trip. Remove other members or use Leave trip instead."
            )
        }
    }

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
