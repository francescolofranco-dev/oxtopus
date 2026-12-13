package dev.lofrancolabs.oxtopus.domain

import dev.lofrancolabs.oxtopus.model.CurrencyOption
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

    private fun firstNonZeroBalance(
        memberId: Long,
        detail: GroupDetailUiModel
    ): Pair<Long, CurrencyOption>? {
        if (detail.memberBalancesByCurrency.isNotEmpty()) {
            for ((currency, balances) in detail.memberBalancesByCurrency) {
                val bal = balances[memberId] ?: 0L
                if (bal != 0L) return bal to currency
            }
            return null
        }
        val bal = detail.memberBalances[memberId] ?: 0L
        return if (bal != 0L) bal to detail.summary.currency else null
    }

    fun checkCanLeaveTrip(detail: GroupDetailUiModel): TripActionCheck {
        if (detail.summary.members.size <= 1) {
            return TripActionCheck.Blocked(
                "You're the only person in this trip. Use Delete trip below to remove it."
            )
        }

        val unsettled = firstNonZeroBalance(detail.summary.identityMemberId, detail)
        if (unsettled != null) {
            val (selfBalance, currency) = unsettled
            val formatted = CurrencyFormatter.formatSigned(selfBalance, currency)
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

        val unsettled = firstNonZeroBalance(member.id, detail)
        if (unsettled != null) {
            val (balance, currency) = unsettled
            val formatted = CurrencyFormatter.formatSigned(balance, currency)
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
