import Foundation

public enum MemberRemovalCheck: Equatable, Sendable {
    case allowed
    case blocked(String)
}

public enum TripActionCheck: Equatable, Sendable {
    case allowed
    case blocked(String)
}

public enum TripAdminRules {

    public static func canDeleteTrip(memberCount: Int) -> Bool {
        memberCount <= 1
    }

    private static func firstNonZeroBalance(
        memberId: Int64,
        detail: GroupDetailUiModel
    ) -> (Int64, CurrencyOption)? {
        if !detail.memberBalancesByCurrency.isEmpty {
            for (currency, balances) in detail.memberBalancesByCurrency {
                let bal = balances[memberId] ?? 0
                if bal != 0 { return (bal, currency) }
            }
            return nil
        }
        let bal = detail.memberBalances[memberId] ?? 0
        return bal != 0 ? (bal, detail.summary.currency) : nil
    }

    public static func checkCanLeaveTrip(detail: GroupDetailUiModel) -> TripActionCheck {
        if detail.summary.members.count <= 1 {
            return .blocked(
                "You're the only person in this trip. Use Delete trip below to remove it."
            )
        }

        if let (selfBalance, currency) = firstNonZeroBalance(memberId: detail.summary.identityMemberId, detail: detail) {
            let formatted = CurrencyFormatter.formatSigned(selfBalance, currency: currency)
            return .blocked(
                "You still have an unsettled balance (\(formatted)) in this trip. Settle up before leaving."
            )
        }

        return .allowed
    }

    public static func checkCanDeleteTrip(detail: GroupDetailUiModel) -> TripActionCheck {
        if canDeleteTrip(memberCount: detail.summary.members.count) {
            return .allowed
        } else {
            return .blocked(
                "Only solo trips can be deleted while other people are in the trip. Remove other members or use Leave trip instead."
            )
        }
    }

    public static func checkCanRemoveMember(member: Member, detail: GroupDetailUiModel) -> MemberRemovalCheck {
        if member.id == detail.summary.identityMemberId {
            return .blocked("You cannot remove yourself from the trip.")
        }

        if let (balance, currency) = firstNonZeroBalance(memberId: member.id, detail: detail) {
            let formatted = CurrencyFormatter.formatSigned(balance, currency: currency)
            return .blocked(
                "\(member.firstName) still has an unsettled balance (\(formatted)) in this trip. Settle up or edit their expenses first."
            )
        }

        let hasExpenses = detail.activities.contains { activity in
            activity.paidByMemberId == member.id || activity.shares.contains { $0.member.id == member.id }
        }
        if hasExpenses {
            return .blocked(
                "\(member.firstName) is part of recorded expenses in this trip. Edit or delete those expenses before removing them."
            )
        }

        return .allowed
    }
}
