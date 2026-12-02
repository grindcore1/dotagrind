package ru.student.dota.grind

import org.junit.Assert.*
import org.junit.Test
import ru.student.dota.grind.model.RecentMatch
import ru.student.dota.grind.model.Result
import ru.student.dota.grind.model.Stats

class StatsTest {
    @Test fun recognizesAccountIdAndSteam64() {
        assertEquals(70388657L, Stats.accountId(" 70388657 "))
        assertEquals(70388657L, Stats.accountId("76561198030654385"))
        assertEquals(4294967295L, Stats.accountId("4294967295"))
    }

    @Test fun rejectsMissingInvalidAndOversizedIds() {
        listOf("", "0", "-1", "abc", "76561197960265728", "4294967296",
            "999999999999999999999999").forEach { input ->
            assertThrows(IllegalArgumentException::class.java) { Stats.accountId(input) }
        }
        assertEquals(9111239590L, Stats.matchId("9111239590"))
        assertThrows(IllegalArgumentException::class.java) { Stats.matchId("9007199254740992") }
    }

    @Test fun calculatesOutcomeForBothTeams() {
        assertEquals(Result.WIN, Stats.result(3, true))
        assertEquals(Result.LOSS, Stats.result(131, true))
        assertEquals(Result.WIN, Stats.result(128, false))
    }

    @Test fun excludesUnknownOutcomesFromWinRate() {
        assertEquals("50%", Stats.winRate(listOf(recent(Result.WIN), recent(Result.LOSS), recent(Result.UNKNOWN))))
        assertEquals("—", Stats.winRate(listOf(recent(Result.UNKNOWN))))
        assertEquals(Result.UNKNOWN, Stats.result(-1, false))
        assertEquals(Result.UNKNOWN, Stats.result(0, null))
    }

    @Test fun formatsStatisticsWithoutInventingMissingValues() {
        assertEquals("3 / — / 7", Stats.kda(3, -1, 7))
        assertEquals("45:42", Stats.duration(2742))
        assertEquals("—", Stats.percentage(0, 0))
        assertEquals("33%", Stats.percentage(1, 3))
    }

    @Test fun namesAvailableRanks() {
        assertEquals("Legend 3", Stats.rank(53))
        assertEquals("Immortal", Stats.rank(80))
        assertEquals("Ранг не указан", Stats.rank(0))
    }

    private fun recent(result: Result) = RecentMatch(2L, 1, 0L, 0, 0, 0, 0, result)
}
