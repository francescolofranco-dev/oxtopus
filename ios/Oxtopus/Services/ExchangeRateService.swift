import Foundation
import OxtopusCore

final class ExchangeRateService {

    private static let frankfurterURL = URL(string: "https://api.frankfurter.dev/v1/latest?base=EUR&symbols=USD,GBP,CHF,JPY")!
    private static let ratesJsonKey = "oxtopus_fx_rates_json"
    private static let fetchedAtMsKey = "oxtopus_fx_fetched_at_ms"
    private static let cacheTtlMs: Int64 = 12 * 60 * 60 * 1000

    private let defaults = UserDefaults.standard

    func getRates(forceRefresh: Bool = false) async -> ExchangeRateTable {
        let cached = readCache()
        let nowMs = Int64(Date().timeIntervalSince1970 * 1000.0)
        if !forceRefresh, let cached, (nowMs - cached.fetchedAtMs) < Self.cacheTtlMs {
            return cached.table
        }

        if let remote = await fetchRemoteRates() {
            writeCache(remote, fetchedAtMs: nowMs)
            return remote
        }

        return cached?.table ?? CurrencyConverter.fallbackRates
    }

    private func fetchRemoteRates() async -> ExchangeRateTable? {
        var request = URLRequest(url: Self.frankfurterURL)
        request.httpMethod = "GET"
        request.timeoutInterval = 6.0
        request.setValue("application/json", forHTTPHeaderField: "Accept")
        do {
            let (data, response) = try await URLSession.shared.data(for: request)
            guard let http = response as? HTTPURLResponse, (200...299).contains(http.statusCode) else {
                return nil
            }
            return parseFrankfurterData(data)
        } catch {
            return nil
        }
    }

    private func parseFrankfurterData(_ data: Data) -> ExchangeRateTable? {
        guard let root = try? JSONSerialization.jsonObject(with: data) as? [String: Any],
              let ratesObj = root["rates"] as? [String: Any] else {
            return nil
        }
        let date = (root["date"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines)
        let resolvedDate = (date?.isEmpty == false) ? date! : "Latest ECB"
        var rates: [CurrencyOption: Double] = [.eur: 1.0]
        for currency in CurrencyOption.allCases where currency != .eur {
            if let num = ratesObj[currency.code] as? NSNumber {
                let val = num.doubleValue
                if val > 0 {
                    rates[currency] = val
                }
            }
        }
        guard rates.count == CurrencyOption.allCases.count else { return nil }
        return ExchangeRateTable(base: .eur, rates: rates, date: resolvedDate, isFallback: false)
    }

    private func readCache() -> (table: ExchangeRateTable, fetchedAtMs: Int64)? {
        guard let raw = defaults.string(forKey: Self.ratesJsonKey),
              let data = raw.data(using: .utf8),
              let table = parseFrankfurterData(data) else {
            return nil
        }
        let fetchedAtMs = Int64(defaults.integer(forKey: Self.fetchedAtMsKey))
        // Note: store as Double in UserDefaults to avoid 32-bit Int overflow on 32-bit, or Int64 via object
        let storedMs = (defaults.object(forKey: Self.fetchedAtMsKey) as? NSNumber)?.int64Value ?? fetchedAtMs
        return (table, storedMs)
    }

    private func writeCache(_ table: ExchangeRateTable, fetchedAtMs: Int64) {
        var ratesDict: [String: Double] = [:]
        for (cur, rate) in table.rates where cur != .eur {
            ratesDict[cur.code] = rate
        }
        let payload: [String: Any] = [
            "date": table.date,
            "rates": ratesDict
        ]
        guard let data = try? JSONSerialization.data(withJSONObject: payload),
              let str = String(data: data, encoding: .utf8) else {
            return
        }
        defaults.set(str, forKey: Self.ratesJsonKey)
        defaults.set(NSNumber(value: fetchedAtMs), forKey: Self.fetchedAtMsKey)
    }
}
