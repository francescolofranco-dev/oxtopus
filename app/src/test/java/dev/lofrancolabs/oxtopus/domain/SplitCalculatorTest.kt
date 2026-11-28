package dev.lofrancolabs.oxtopus.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SplitCalculatorTest {

    @Test
    fun equalSplit_evenDivision_dividesWithoutRemainder() {
        val result = SplitCalculator.calculateEqualSplits(
            totalCents = 4800L,
            participantIds = listOf(1L, 2L, 3L, 4L),
            payerId = 1L
        )
        assertTrue(result is SplitCalculationResult.Success)
        val splits = (result as SplitCalculationResult.Success).splits
        assertEquals(mapOf(1L to 1200L, 2L to 1200L, 3L to 1200L, 4L to 1200L), splits)
        assertEquals(4800L, splits.values.sum())
    }

    @Test
    fun equalSplit_unevenDivision_assignsRemainderToNonPayersFirst() {
        val result = SplitCalculator.calculateEqualSplits(
            totalCents = 1000L, // €10.00 among 3 people -> 333, 333, 334
            participantIds = listOf(1L, 2L, 3L),
            payerId = 1L
        )
        assertTrue(result is SplitCalculationResult.Success)
        val splits = (result as SplitCalculationResult.Success).splits
        assertEquals(333L, splits[1L])
        assertEquals(334L, splits[2L])
        assertEquals(333L, splits[3L])
        assertEquals(1000L, splits.values.sum())
    }

    @Test
    fun exactSplits_validSum_succeeds() {
        val result = SplitCalculator.validateAndBuildExactSplits(
            totalCents = 5000L,
            exactCentsByMember = mapOf(1L to 2000L, 2L to 3000L, 3L to 0L)
        )
        assertTrue(result is SplitCalculationResult.Success)
        val splits = (result as SplitCalculationResult.Success).splits
        assertEquals(mapOf(1L to 2000L, 2L to 3000L), splits)
    }

    @Test
    fun exactSplits_mismatchedSum_returnsError() {
        val result = SplitCalculator.validateAndBuildExactSplits(
            totalCents = 5000L,
            exactCentsByMember = mapOf(1L to 2000L, 2L to 2500L)
        )
        assertTrue(result is SplitCalculationResult.Error)
    }

    @Test
    fun percentSplits_mustTotal100Percent_andDistributeRemainderFairly() {
        val invalid = SplitCalculator.validateAndBuildPercentSplits(
            totalCents = 1000L,
            basisPointsByMember = mapOf(1L to 5000, 2L to 4000)
        )
        assertTrue(invalid is SplitCalculationResult.Error)

        val valid = SplitCalculator.validateAndBuildPercentSplits(
            totalCents = 1001L,
            basisPointsByMember = mapOf(1L to 5000, 2L to 5000)
        )
        assertTrue(valid is SplitCalculationResult.Success)
        val splits = (valid as SplitCalculationResult.Success).splits
        assertEquals(1001L, splits.values.sum())
        assertEquals(501L, splits[1L])
        assertEquals(500L, splits[2L])
    }

    @Test
    fun shareSplits_proportionalAllocation_preservesExactTotal() {
        val result = SplitCalculator.validateAndBuildShareSplits(
            totalCents = 1000L,
            sharesByMember = mapOf(1L to 2, 2L to 1)
        )
        assertTrue(result is SplitCalculationResult.Success)
        val splits = (result as SplitCalculationResult.Success).splits
        assertEquals(667L, splits[1L])
        assertEquals(333L, splits[2L])
        assertEquals(1000L, splits.values.sum())
    }
}
