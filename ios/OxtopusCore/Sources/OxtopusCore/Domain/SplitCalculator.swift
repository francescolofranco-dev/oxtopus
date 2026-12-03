import Foundation

public enum SplitCalculationResult: Equatable, Sendable {
    case success([Int64: Int64])
    case error(String)
}

public enum SplitCalculator {

    public static func calculateEqualSplits(
        totalCents: Int64,
        participantIds: [Int64],
        payerId: Int64
    ) -> SplitCalculationResult {
        if totalCents <= 0 {
            return .error("Amount must be greater than zero.")
        }
        let uniqueParticipants = Array(Set(participantIds)).sorted()
        if uniqueParticipants.isEmpty {
            return .error("Select at least one participant.")
        }

        let count = Int64(uniqueParticipants.count)
        let baseShare = totalCents / count
        let remainder = Int(totalCents % count)

        var orderedForRemainder = uniqueParticipants.filter { $0 != payerId }
        if uniqueParticipants.contains(payerId) {
            orderedForRemainder.append(payerId)
        }

        var result: [Int64: Int64] = [:]
        for id in uniqueParticipants {
            result[id] = baseShare
        }
        for idx in 0..<remainder {
            let memberId = orderedForRemainder[idx]
            result[memberId, default: 0] += 1
        }
        return .success(result)
    }

    public static func validateAndBuildExactSplits(
        totalCents: Int64,
        exactCentsByMember: [Int64: Int64]
    ) -> SplitCalculationResult {
        if totalCents <= 0 {
            return .error("Amount must be greater than zero.")
        }
        let positiveEntries = exactCentsByMember.filter { $0.value > 0 }
        if positiveEntries.isEmpty {
            return .error("Enter at least one member amount.")
        }
        if exactCentsByMember.values.contains(where: { $0 < 0 }) {
            return .error("Split amounts cannot be negative.")
        }
        let sum = exactCentsByMember.values.reduce(Int64(0), +)
        if sum != totalCents {
            let diff = totalCents - sum
            if diff > 0 {
                return .error("Exact shares are short by \(Double(diff) / 100.0) (\(diff)¢).")
            } else {
                return .error("Exact shares exceed total by \(Double(-diff) / 100.0) (\(-diff)¢).")
            }
        }
        return .success(positiveEntries)
    }

    public static func validateAndBuildPercentSplits(
        totalCents: Int64,
        basisPointsByMember: [Int64: Int]
    ) -> SplitCalculationResult {
        if totalCents <= 0 {
            return .error("Amount must be greater than zero.")
        }
        if basisPointsByMember.values.contains(where: { $0 < 0 }) {
            return .error("Percentages cannot be negative.")
        }
        let totalBasisPoints = basisPointsByMember.values.reduce(0, +)
        if totalBasisPoints != 10_000 {
            let formatted = String(format: "%.2f", locale: Locale(identifier: "en_US_POSIX"), Double(totalBasisPoints) / 100.0)
            return .error("Percentages must total 100% (currently \(formatted)%).")
        }
        let nonZeroWeights = basisPointsByMember
            .filter { $0.value > 0 }
            .mapValues { Int64($0) }
        return .success(distributeByWeights(totalCents: totalCents, weights: nonZeroWeights))
    }

    public static func validateAndBuildShareSplits(
        totalCents: Int64,
        sharesByMember: [Int64: Int]
    ) -> SplitCalculationResult {
        if totalCents <= 0 {
            return .error("Amount must be greater than zero.")
        }
        if sharesByMember.values.contains(where: { $0 < 0 }) {
            return .error("Shares cannot be negative.")
        }
        let nonZeroWeights = sharesByMember
            .filter { $0.value > 0 }
            .mapValues { Int64($0) }
        if nonZeroWeights.isEmpty {
            return .error("Assign at least 1 share to a member.")
        }
        return .success(distributeByWeights(totalCents: totalCents, weights: nonZeroWeights))
    }

    private static func distributeByWeights(totalCents: Int64, weights: [Int64: Int64]) -> [Int64: Int64] {
        let totalWeight = weights.values.reduce(Int64(0), +)
        let sortedEntries = weights.sorted { $0.key < $1.key }

        var baseAllocations: [Int64: Int64] = [:]
        var remainders: [(memberId: Int64, rem: Int64)] = []
        var allocated: Int64 = 0

        for (memberId, weight) in sortedEntries {
            let numerator = totalCents * weight
            let floorShare = numerator / totalWeight
            let rem = numerator % totalWeight
            baseAllocations[memberId] = floorShare
            allocated += floorShare
            remainders.append((memberId: memberId, rem: rem))
        }

        let leftover = Int(totalCents - allocated)
        let prioritized = remainders.sorted { lhs, rhs in
            if lhs.rem != rhs.rem { return lhs.rem > rhs.rem }
            return lhs.memberId < rhs.memberId
        }
        for idx in 0..<leftover {
            let memberId = prioritized[idx].memberId
            baseAllocations[memberId, default: 0] += 1
        }

        return baseAllocations.filter { $0.value > 0 }
    }
}
