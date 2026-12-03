import Foundation

public enum TripDateFormatter {

    private static let monthFormatter: DateFormatter = {
        let df = DateFormatter()
        df.locale = Locale(identifier: "en_US_POSIX")
        df.dateFormat = "MMM"
        return df
    }()

    public static func formatTripDateRange(
        createdAtEpochMs: Int64,
        activityEpochs: [Int64],
        calendar: Calendar = .current,
        referenceYear: Int? = nil
    ) -> String {
        let refYear = referenceYear ?? calendar.component(.year, from: Date())
        let epochs = activityEpochs.isEmpty ? [createdAtEpochMs] : activityEpochs
        let minEpoch = epochs.min() ?? createdAtEpochMs
        let maxEpoch = epochs.max() ?? createdAtEpochMs

        let startDate = Date(timeIntervalSince1970: TimeInterval(minEpoch) / 1000.0)
        let endDate = Date(timeIntervalSince1970: TimeInterval(maxEpoch) / 1000.0)

        let startComps = calendar.dateComponents([.year, .month, .day], from: startDate)
        let endComps = calendar.dateComponents([.year, .month, .day], from: endDate)

        let mf = DateFormatter()
        mf.locale = Locale(identifier: "en_US_POSIX")
        mf.calendar = calendar
        mf.dateFormat = "MMM"

        let startMonth = mf.string(from: startDate)
        let endMonth = mf.string(from: endDate)

        let sy = startComps.year ?? refYear
        let sm = startComps.month ?? 1
        let sd = startComps.day ?? 1
        let ey = endComps.year ?? refYear
        let em = endComps.month ?? 1
        let ed = endComps.day ?? 1

        if sy == ey && sm == em && sd == ed {
            return sy == refYear ? "\(startMonth) \(sd)" : "\(startMonth) \(sd), \(sy)"
        }
        if sy == ey && sm == em {
            return sy == refYear ? "\(startMonth) \(sd) - \(ed)" : "\(startMonth) \(sd) - \(ed), \(sy)"
        }
        if sy == ey {
            return sy == refYear ? "\(startMonth) \(sd) - \(endMonth) \(ed)" : "\(startMonth) \(sd) - \(endMonth) \(ed), \(sy)"
        }
        return "\(startMonth) \(sd), \(sy) - \(endMonth) \(ed), \(ey)"
    }

    public static func formatMonthAndDay(
        epochMs: Int64,
        calendar: Calendar = .current
    ) -> (month: String, day: String) {
        let date = Date(timeIntervalSince1970: TimeInterval(epochMs) / 1000.0)
        let mf = DateFormatter()
        mf.locale = Locale(identifier: "en_US_POSIX")
        mf.calendar = calendar
        mf.dateFormat = "MMM"
        let month = mf.string(from: date)
        let day = calendar.component(.day, from: date)
        return (month, "\(day)")
    }

    public static func shortMemberName(_ fullName: String) -> String {
        let trimmed = fullName.trimmingCharacters(in: .whitespacesAndNewlines)
        let parts = trimmed.split(whereSeparator: { $0.isWhitespace }).map(String.init)
        if parts.isEmpty { return trimmed }
        if parts.count == 1 { return parts[0] }
        let lastInitial = parts.last?.first.map(String.init) ?? ""
        return "\(parts[0]) \(lastInitial)."
    }
}
