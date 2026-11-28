package dev.lofrancolabs.oxtopus.domain

sealed class SplitCalculationResult {
    data class Success(val splits: Map<Long, Long>) : SplitCalculationResult()
    data class Error(val message: String) : SplitCalculationResult()
}

object SplitCalculator {

    /**
     * Divides [totalCents] equally among [participantIds].
     * Remainder cents are distributed 1 cent at a time to non-payer participants first
     * (sorted by member ID for determinism) so the total sum always equals [totalCents].
     */
    fun calculateEqualSplits(
        totalCents: Long,
        participantIds: List<Long>,
        payerId: Long
    ): SplitCalculationResult {
        if (totalCents <= 0L) {
            return SplitCalculationResult.Error("Amount must be greater than zero.")
        }
        val uniqueParticipants = participantIds.distinct().sorted()
        if (uniqueParticipants.isEmpty()) {
            return SplitCalculationResult.Error("Select at least one participant.")
        }

        val count = uniqueParticipants.size.toLong()
        val baseShare = totalCents / count
        val remainder = (totalCents % count).toInt()

        val orderedForRemainder = buildList {
            addAll(uniqueParticipants.filter { it != payerId })
            if (payerId in uniqueParticipants) add(payerId)
        }

        val result = linkedMapOf<Long, Long>()
        uniqueParticipants.forEach { result[it] = baseShare }
        for (idx in 0 until remainder) {
            val memberId = orderedForRemainder[idx]
            result[memberId] = (result[memberId] ?: 0L) + 1L
        }
        return SplitCalculationResult.Success(result)
    }

    /**
     * Validates exact cent allocations sum to [totalCents].
     */
    fun validateAndBuildExactSplits(
        totalCents: Long,
        exactCentsByMember: Map<Long, Long>
    ): SplitCalculationResult {
        if (totalCents <= 0L) {
            return SplitCalculationResult.Error("Amount must be greater than zero.")
        }
        val positiveEntries = exactCentsByMember.filterValues { it > 0L }
        if (positiveEntries.isEmpty()) {
            return SplitCalculationResult.Error("Enter at least one member amount.")
        }
        if (exactCentsByMember.values.any { it < 0L }) {
            return SplitCalculationResult.Error("Split amounts cannot be negative.")
        }
        val sum = exactCentsByMember.values.sum()
        if (sum != totalCents) {
            val diff = totalCents - sum
            return SplitCalculationResult.Error(
                if (diff > 0) "Exact shares are short by ${diff / 100.0} (${diff}¢)."
                else "Exact shares exceed total by ${(-diff) / 100.0} (${-diff}¢)."
            )
        }
        return SplitCalculationResult.Success(positiveEntries)
    }

    /**
     * Allocates [totalCents] according to percentages expressed in basis points (100.00% = 10_000).
     * Uses largest-remainder rounding so the sum of splits always equals [totalCents].
     */
    fun validateAndBuildPercentSplits(
        totalCents: Long,
        basisPointsByMember: Map<Long, Int>
    ): SplitCalculationResult {
        if (totalCents <= 0L) {
            return SplitCalculationResult.Error("Amount must be greater than zero.")
        }
        if (basisPointsByMember.values.any { it < 0 }) {
            return SplitCalculationResult.Error("Percentages cannot be negative.")
        }
        val totalBasisPoints = basisPointsByMember.values.sum()
        if (totalBasisPoints != 10_000) {
            return SplitCalculationResult.Error(
                "Percentages must total 100% (currently ${String.format(java.util.Locale.US, "%.2f", totalBasisPoints / 100.0)}%)."
            )
        }
        val nonZeroWeights = basisPointsByMember.filterValues { it > 0 }.mapValues { it.value.toLong() }
        return SplitCalculationResult.Success(distributeByWeights(totalCents, nonZeroWeights))
    }

    /**
     * Allocates [totalCents] proportionally according to share weights (e.g. 2 shares vs 1 share).
     * Uses largest-remainder rounding so the sum of splits always equals [totalCents].
     */
    fun validateAndBuildShareSplits(
        totalCents: Long,
        sharesByMember: Map<Long, Int>
    ): SplitCalculationResult {
        if (totalCents <= 0L) {
            return SplitCalculationResult.Error("Amount must be greater than zero.")
        }
        if (sharesByMember.values.any { it < 0 }) {
            return SplitCalculationResult.Error("Shares cannot be negative.")
        }
        val nonZeroWeights = sharesByMember.filterValues { it > 0 }.mapValues { it.value.toLong() }
        if (nonZeroWeights.isEmpty()) {
            return SplitCalculationResult.Error("Assign at least 1 share to a member.")
        }
        return SplitCalculationResult.Success(distributeByWeights(totalCents, nonZeroWeights))
    }

    private fun distributeByWeights(totalCents: Long, weights: Map<Long, Long>): Map<Long, Long> {
        val totalWeight = weights.values.sum()
        val sortedEntries = weights.entries.sortedBy { it.key }
        val baseAllocations = linkedMapOf<Long, Long>()
        val remainders = mutableListOf<Pair<Long, Long>>() // memberId to remainder numerator

        var allocated = 0L
        for ((memberId, weight) in sortedEntries) {
            val numerator = totalCents * weight
            val floorShare = numerator / totalWeight
            val rem = numerator % totalWeight
            baseAllocations[memberId] = floorShare
            allocated += floorShare
            remainders += memberId to rem
        }

        val leftover = (totalCents - allocated).toInt()
        val prioritized = remainders.sortedWith(
            compareByDescending<Pair<Long, Long>> { it.second }.thenBy { it.first }
        )
        for (i in 0 until leftover) {
            val memberId = prioritized[i].first
            baseAllocations[memberId] = (baseAllocations[memberId] ?: 0L) + 1L
        }
        return baseAllocations.filterValues { it > 0L }
    }
}
