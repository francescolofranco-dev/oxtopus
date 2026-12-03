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

    public static func checkCanLeaveTrip(detail: GroupDetailUiModel) -> TripActionCheck {
        if detail.summary.members.count <= 1 {
            return .blocked(
                "You're the only person in this trip. Use Delete trip below to remove it."
            )
        }

        let selfBalance = detail.memberBalances[detail.summary.identityMemberId] ?? 0
        if selfBalance != 0 {
            let formatted = CurrencyFormatter.formatSigned(selfBalance, currency: detail.summary.currency)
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

        let balance = detail.memberBalances[member.id] ?? 0
        if balance != 0 {
            let formatted = CurrencyFormatter.formatSigned(balance, currency: detail.summary.currency)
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
