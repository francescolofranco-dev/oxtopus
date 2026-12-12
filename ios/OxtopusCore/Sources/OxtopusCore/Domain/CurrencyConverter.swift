import Foundation

public struct ExchangeRateTable: Equatable, Sendable {
    public let base: CurrencyOption
    public let rates: [CurrencyOption: Double]
    public let date: String
    public let isFallback: Bool

    public init(
        base: CurrencyOption = .eur,
        rates: [CurrencyOption: Double],
        date: String,
        isFallback: Bool = false
    ) {
        self.base = base
        self.rates = rates
        self.date = date
        self.isFallback = isFallback
    }

    public func rate(from: CurrencyOption, to: CurrencyOption) -> Double {
        if from == to { return 1.0 }
        let fromRate = rates[from] ?? 1.0
        let toRate = rates[to] ?? 1.0
        if fromRate <= 0 || toRate <= 0 { return 1.0 }
        return toRate / fromRate
    }
}

public enum CurrencyConverter {

    public static let fallbackRates = ExchangeRateTable(
        base: .eur,
        rates: [
            .eur: 1.0,
            .usd: 1.08,
            .gbp: 0.84,
            .chf: 0.94,
            .jpy: 163.0
        ],
        date: "Offline estimate",
        isFallback: true
    )

    public static func convertAmountCents(
        _ amountCents: Int64,
        from: CurrencyOption,
        to: CurrencyOption,
        table: ExchangeRateTable
    ) -> Int64 {
        if from == to || amountCents == 0 { return amountCents }
        let rate = Decimal(table.rate(from: from, to: to))
        var scaled = Decimal(amountCents) * rate
        if to.decimalDigits == 0 {
            scaled /= Decimal(100)
            var rounded = Decimal()
            NSDecimalRound(&rounded, &scaled, 0, .plain)
            let whole = NSDecimalNumber(decimal: rounded).int64Value * 100
            return amountCents > 0 ? max(100, whole) : whole
        } else {
            var rounded = Decimal()
            NSDecimalRound(&rounded, &scaled, 0, .plain)
            let cents = NSDecimalNumber(decimal: rounded).int64Value
            return amountCents > 0 ? max(1, cents) : cents
        }
    }

    public static func convertExpenseSplits(
        totalAmountCents: Int64,
        splits: [Int64: Int64],
        from: CurrencyOption,
        to: CurrencyOption,
        table: ExchangeRateTable
    ) -> (Int64, [Int64: Int64]) {
        if from == to { return (totalAmountCents, splits) }
        let convertedTotal = convertAmountCents(totalAmountCents, from: from, to: to, table: table)
        let positiveEntries = splits.filter { $0.value > 0 }
        if positiveEntries.isEmpty {
            return (convertedTotal, [:])
        }

        let unitStep: Int64 = to.decimalDigits == 0 ? 100 : 1
        var result: [Int64: Int64] = [:]
        for (memberId, owed) in positiveEntries {
            result[memberId] = convertAmountCents(owed, from: from, to: to, table: table)
        }

        let currentSum = result.values.reduce(0, +)
        let remainder = convertedTotal - currentSum
        if remainder != 0 {
            let orderedIds = result
                .sorted { lhs, rhs in
                    if lhs.value != rhs.value { return lhs.value > rhs.value }
                    return lhs.key < rhs.key
                }
                .map(\.key)
            if remainder > 0, let primaryId = orderedIds.first {
                result[primaryId, default: 0] += remainder
            } else {
                var toSubtract = -remainder
                for memberId in orderedIds {
                    if toSubtract <= 0 { break }
                    let current = result[memberId] ?? 0
                    let maxDeductible = (max(0, current - unitStep) / unitStep) * unitStep
                    let deduct = min(toSubtract, maxDeductible)
                    if deduct > 0 {
                        result[memberId] = current - deduct
                        toSubtract -= deduct
                    }
                }
                if toSubtract > 0 {
                    for memberId in orderedIds {
                        if toSubtract <= 0 { break }
                        let current = result[memberId] ?? 0
                        let deduct = min(toSubtract, current)
                        if deduct > 0 {
                            result[memberId] = current - deduct
                            toSubtract -= deduct
                        }
                    }
                }
            }
        }
        return (convertedTotal, result)
    }

    public static func formatRate(from: CurrencyOption, to: CurrencyOption, table: ExchangeRateTable) -> String {
        let rate = table.rate(from: from, to: to)
        let format = rate >= 10.0 ? "%.2f" : "%.4f"
        let formatted = String(format: format, locale: Locale(identifier: "en_US_POSIX"), rate)
        return "1 \(from.code) = \(formatted) \(to.code)"
    }

    public static func formatMultiCurrencyAmounts(
        _ amountsByCurrency: [CurrencyOption: Int64],
        primaryCurrency: CurrencyOption
    ) -> String {
        let nonZero = amountsByCurrency.filter { $0.value != 0 }
        if nonZero.isEmpty {
            return CurrencyFormatter.format(0, currency: primaryCurrency)
        }
        let ordered = nonZero.sorted { lhs, rhs in
            if lhs.key == primaryCurrency && rhs.key != primaryCurrency { return true }
            if rhs.key == primaryCurrency && lhs.key != primaryCurrency { return false }
            return lhs.key.code < rhs.key.code
        }
        return ordered
            .map { CurrencyFormatter.format($0.value, currency: $0.key) }
            .joined(separator: " · ")
    }
}
