import Foundation

public enum CurrencyFormatter {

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

    public static func parseInputToCents(_ raw: String, currency: CurrencyOption) -> Int64? {
        let normalized = raw
            .trimmingCharacters(in: .whitespacesAndNewlines)
            .replacingOccurrences(of: ",", with: ".")
        guard !normalized.isEmpty else { return nil }
        guard let parsed = Decimal(string: normalized, locale: usLocale),
              !parsed.isNaN,
              parsed > 0 else {
            return nil
        }

        var scaled = parsed * Decimal(100)
        var rounded = Decimal()
        NSDecimalRound(&rounded, &scaled, 0, .plain)
        return NSDecimalNumber(decimal: rounded).int64Value
    }
}
