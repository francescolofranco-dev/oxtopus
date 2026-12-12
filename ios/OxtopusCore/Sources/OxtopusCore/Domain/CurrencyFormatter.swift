import Foundation

public enum AmountInputResult: Equatable, Sendable {
    case valid(Int64)
    case invalid(String)
}

public enum CurrencyFormatter {

    public static let maxAmountCents: Int64 = 99_999_999_999
    private static let usLocale = Locale(identifier: "en_US_POSIX")

    public static func format(_ amountCents: Int64, currency: CurrencyOption) -> String {
        let absCents = amountCents == Int64.min ? Int64.max : abs(amountCents)
        let formatter = NumberFormatter()
        formatter.locale = usLocale
        formatter.numberStyle = .decimal
        formatter.usesGroupingSeparator = true

        if currency.decimalDigits == 0 {
            let whole = (absCents + 50) / 100
            formatter.minimumFractionDigits = 0
            formatter.maximumFractionDigits = 0
            let formatted = formatter.string(from: NSNumber(value: whole)) ?? "\(whole)"
            return "\(currency.symbol)\(formatted)"
        } else {
            let value = Double(absCents) / 100.0
            formatter.minimumFractionDigits = 2
            formatter.maximumFractionDigits = 2
            let formatted = formatter.string(from: NSNumber(value: value)) ?? String(format: "%.2f", value)
            return "\(currency.symbol)\(formatted)"
        }
    }

    /// Uses true minus sign U+2212 (`−`) when negative and `+` when positive.
    public static func formatSigned(_ amountCents: Int64, currency: CurrencyOption) -> String {
        let prefix: String
        if amountCents < 0 {
            prefix = "−"
        } else if amountCents > 0 {
            prefix = "+"
        } else {
            prefix = ""
        }
        return "\(prefix)\(format(amountCents, currency: currency))"
    }

    public static func centsToInputString(_ amountCents: Int64, currency: CurrencyOption) -> String {
        if amountCents <= 0 { return "" }
        if currency.decimalDigits == 0 {
            return String((amountCents + 50) / 100)
        } else {
            return String(format: "%.2f", locale: usLocale, Double(amountCents) / 100.0)
        }
    }

    public static func validateAndParseInput(_ raw: String, currency: CurrencyOption) -> AmountInputResult {
        let normalized = raw
            .trimmingCharacters(in: .whitespacesAndNewlines)
            .replacingOccurrences(of: ",", with: ".")
        guard !normalized.isEmpty else {
            return .invalid("Enter an amount greater than zero.")
        }
        guard normalized.range(of: #"^(\d+(\.\d*)?|\.\d+)$"#, options: .regularExpression) != nil,
              let parsed = Decimal(string: normalized, locale: usLocale),
              !parsed.isNaN,
              parsed > 0 else {
            return .invalid("Enter a valid amount greater than zero.")
        }

        if let dotIndex = normalized.firstIndex(of: ".") {
            let fractional = normalized[normalized.index(after: dotIndex)...]
            if currency.decimalDigits == 0 {
                if !fractional.isEmpty {
                    return .invalid("\(currency.code) amounts must be whole numbers.")
                }
            } else if fractional.count > currency.decimalDigits {
                return .invalid("Use at most \(currency.decimalDigits) decimal places.")
            }
        }

        var scaled = parsed * Decimal(100)
        var rounded = Decimal()
        NSDecimalRound(&rounded, &scaled, 0, .plain)
        if rounded > Decimal(maxAmountCents) {
            return .invalid("Amount must be \(format(maxAmountCents, currency: currency)) or less.")
        }
        return .valid(NSDecimalNumber(decimal: rounded).int64Value)
    }

    public static func validateAmountInput(_ raw: String, currency: CurrencyOption) -> String? {
        if case .invalid(let message) = validateAndParseInput(raw, currency: currency) {
            return message
        }
        return nil
    }

    public static func parseInputToCents(_ raw: String, currency: CurrencyOption) -> Int64? {
        if case .valid(let cents) = validateAndParseInput(raw, currency: currency) {
            return cents
        }
        return nil
    }
}
