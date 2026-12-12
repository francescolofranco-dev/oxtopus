import Foundation

public struct SelfProfileStats: Equatable, Sendable {
    public let tripCount: Int
    public let paidValue: String
    public let paidLabel: String
    public let netValue: String
    public let netLabel: String
    public let netSign: Int

    public init(
        tripCount: Int,
        paidValue: String,
        paidLabel: String,
        netValue: String,
        netLabel: String,
        netSign: Int
    ) {
        self.tripCount = tripCount
        self.paidValue = paidValue
        self.paidLabel = paidLabel
        self.netValue = netValue
        self.netLabel = netLabel
        self.netSign = netSign
    }
}

public enum ProfileHelper {

    public static func needsDisplayName(_ userName: String) -> Bool {
        let trimmed = userName.trimmingCharacters(in: .whitespacesAndNewlines)
        return trimmed.isEmpty || trimmed.caseInsensitiveCompare("You") == .orderedSame
    }

    public static func formatCurrentUserLabel(_ name: String) -> String {
        let trimmed = name.trimmingCharacters(in: .whitespacesAndNewlines)
        if trimmed.isEmpty || trimmed.caseInsensitiveCompare("You") == .orderedSame {
            return "You"
        }
        return "You (\(trimmed))"
    }

    public static func validateDisplayName(_ input: String) -> String? {
        let trimmed = input.trimmingCharacters(in: .whitespacesAndNewlines)
        if trimmed.isEmpty {
            return "Enter your name"
        }
        if trimmed.caseInsensitiveCompare("You") == .orderedSame {
            return "Please choose your own name instead of \"You\""
        }
        return nil
    }

    public static func validateOptionalEmail(_ input: String) -> String? {
        let trimmed = input.trimmingCharacters(in: .whitespacesAndNewlines)
        if trimmed.isEmpty { return nil }
        let pattern = #"^[^\s@]+@[^\s@]+\.[^\s@]{2,}$"#
        if trimmed.range(of: pattern, options: .regularExpression) != nil {
            return nil
        }
        return "Enter a valid email address"
    }

    public static func tripsForProfile(
        allTrips: [GroupSummary],
        memberId: Int64,
        isSelf: Bool
    ) -> [GroupSummary] {
        if isSelf {
            return allTrips
        }
        return allTrips.filter { trip in
            trip.members.contains { $0.id == memberId }
        }
    }

    public static func computeSelfStats(trips: [GroupSummary]) -> SelfProfileStats {
        var paidByCurrency: [CurrencyOption: Int64] = [:]
        for trip in trips {
            paidByCurrency[trip.currency, default: 0] += trip.youPaidCents
        }
        paidByCurrency = paidByCurrency.filter { $0.value > 0 }

        let paidValue: String
        let paidLabel: String
        if paidByCurrency.isEmpty {
            let fallback = trips.first?.currency ?? .eur
            paidValue = CurrencyFormatter.format(0, currency: fallback)
            paidLabel = "Paid"
        } else if paidByCurrency.count == 1, let first = paidByCurrency.first {
            paidValue = CurrencyFormatter.format(first.value, currency: first.key)
            paidLabel = "Paid"
        } else if let dominant = paidByCurrency.max(by: { $0.value < $1.value }) {
            paidValue = CurrencyFormatter.format(dominant.value, currency: dominant.key)
            paidLabel = "Paid (\(dominant.key.code))"
        } else {
            paidValue = CurrencyFormatter.format(0, currency: .eur)
            paidLabel = "Paid"
        }

        var netByCurrency: [CurrencyOption: Int64] = [:]
        for trip in trips {
            netByCurrency[trip.currency, default: 0] += trip.currentUserBalanceCents
        }
        netByCurrency = netByCurrency.filter { $0.value != 0 }

        let netValue: String
        let netLabel: String
        let netSign: Int
        if netByCurrency.isEmpty {
            netValue = "Even"
            netLabel = "Net"
            netSign = 0
        } else if netByCurrency.count == 1, let first = netByCurrency.first {
            netValue = CurrencyFormatter.formatSigned(first.value, currency: first.key)
            netLabel = "Net"
            netSign = first.value > 0 ? 1 : -1
        } else if let dominant = netByCurrency.max(by: { abs($0.value) < abs($1.value) }) {
            netValue = CurrencyFormatter.formatSigned(dominant.value, currency: dominant.key)
            netLabel = "Net (\(dominant.key.code))"
            netSign = dominant.value > 0 ? 1 : -1
        } else {
            netValue = "Even"
            netLabel = "Net"
            netSign = 0
        }

        return SelfProfileStats(
            tripCount: trips.count,
            paidValue: paidValue,
            paidLabel: paidLabel,
            netValue: netValue,
            netLabel: netLabel,
            netSign: netSign
        )
    }
}
