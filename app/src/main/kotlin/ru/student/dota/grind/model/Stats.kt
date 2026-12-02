package ru.student.dota.grind.model

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

object Stats {
    private const val steamBase = 76561197960265728L
    private const val maxAccount = 4294967295L
    private const val maxMatch = 9007199254740991L
    private val dateFormat = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.forLanguageTag("ru"))
    private val ranks = listOf("", "Herald", "Guardian", "Crusader", "Archon", "Legend",
        "Ancient", "Divine", "Immortal")

    fun accountId(raw: String): Long {
        val id = positiveNumber(raw)
        if (id > steamBase && id <= steamBase + maxAccount) return id - steamBase
        require(id <= maxAccount) { "Проверьте SteamID64 или ID игрока." }
        return id
    }

    fun matchId(raw: String): Long {
        val id = positiveNumber(raw)
        require(id <= maxMatch) { "Проверьте ID матча." }
        return id
    }

    private fun positiveNumber(raw: String): Long {
        val value = raw.trim()
        require(value.isNotEmpty() && value.all { it in '0'..'9' }) { "Введите числовой ID." }
        return value.toLongOrNull()?.takeIf { it > 0 }
            ?: throw IllegalArgumentException("Проверьте ID.")
    }

    fun result(slot: Int, radiantWon: Boolean?): Result = when {
        radiantWon == null || slot !in 0..255 -> Result.UNKNOWN
        (slot < 128) == radiantWon -> Result.WIN
        else -> Result.LOSS
    }

    fun winRate(matches: List<RecentMatch>): String =
        percentage(matches.count { it.result == Result.WIN }, matches.count { it.result != Result.UNKNOWN })

    fun percentage(part: Int, total: Int): String =
        if (total <= 0 || part !in 0..total) "—" else (100.0 * part / total).roundToInt().toString() + "%"

    fun display(value: Int): String = if (value < 0) "—" else value.toString()

    fun kda(kills: Int, deaths: Int, assists: Int): String =
        listOf(kills, deaths, assists).joinToString(" / ", transform = ::display)

    fun duration(seconds: Int): String =
        if (seconds < 0) "—" else String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60)

    fun date(seconds: Long): String = if (seconds in 1..253402300799L) {
        dateFormat.format(Instant.ofEpochSecond(seconds).atZone(ZoneId.systemDefault()))
    } else "Дата неизвестна"

    fun rank(tier: Int): String {
        val rank = tier / 10
        val stars = tier % 10
        if (rank !in 1..ranks.lastIndex) return "Ранг не указан"
        return if (rank != ranks.lastIndex && stars in 1..5) ranks[rank] + " " + stars else ranks[rank]
    }
}
