package ru.student.dota.grind.model

enum class Result { WIN, LOSS, UNKNOWN }

data class Hero(
    val id: Int,
    val name: String,
    val attribute: String,
    val attack: String,
    val roles: List<String>,
    val icon: String,
    val ranks: Map<Int, RankStats>,
)

data class RankStats(val picks: Int, val wins: Int) {
    val winRatio: Double get() = if (picks <= 0) -1.0 else wins.toDouble() / picks
}

data class Player(val id: Long, val name: String, val avatar: String = "")
data class WinLoss(val wins: Int, val losses: Int) { val total: Int get() = wins + losses }
data class Profile(val player: Player, val rank: Int, val matches: List<RecentMatch>, val lifetime: WinLoss?)

data class Ability(val name: String, val type: List<String>, val icon: String)
data class Item(val name: String, val icon: String, val count: Int)
data class HeroBuild(val position: Int, val sample: Int, val starting: List<Item>, val core: List<Item>)
data class HeroGuide(val abilities: List<Ability>, val build: HeroBuild?)
data class AbilityInfo(val id: Int, val name: String, val icon: String, val talent: Boolean)
data class TalentTier(val level: Int, val options: List<AbilityInfo>)
data class RankedRate(val rank: Int, val winRate: Double?, val pickRate: Double?)
data class MetaPosition(val position: Int, val heroId: Int, val matches: Int, val winRate: Double)

data class RecentMatch(
    val id: Long,
    val heroId: Int,
    val startsAt: Long,
    val duration: Int,
    val kills: Int,
    val deaths: Int,
    val assists: Int,
    val result: Result,
)

data class Participant(
    val heroId: Int,
    val name: String,
    val radiant: Boolean,
    val kills: Int,
    val deaths: Int,
    val assists: Int,
    val gpm: Int,
    val xpm: Int,
    val lastHits: Int,
    val accountId: Long,
    val avatar: String,
    val stats: ParticipantStats = ParticipantStats(),
    val equipment: Equipment = Equipment(),
    val upgrades: List<Int> = emptyList(),
)

data class ParticipantStats(
    val level: Int? = null,
    val netWorth: Int? = null,
    val heroDamage: Int? = null,
    val towerDamage: Int? = null,
    val healing: Int? = null,
    val denies: Int? = null,
    val wards: Int? = null,
    val sentries: Int? = null,
    val fightParticipation: Double? = null,
)

data class Equipment(
    val inventory: List<Int?> = emptyList(),
    val backpack: List<Int?> = emptyList(),
    val neutral: Int? = null,
    val neutralEnhancement: Int? = null,
)

data class TrendPoint(val seconds: Int, val value: Int)
data class MatchTrend(val points: List<TrendPoint> = emptyList(), val fromPlayerTotals: Boolean = false) {
    val available: Boolean get() = points.size >= 2
}

data class Match(
    val id: Long,
    val radiantName: String,
    val direName: String,
    val radiantWon: Boolean?,
    val radiantScore: Int,
    val direScore: Int,
    val startsAt: Long,
    val duration: Int,
    val participants: List<Participant>,
    val goldLead: MatchTrend,
    val xpLead: MatchTrend = MatchTrend(),
    val firstBlood: Int? = null,
)
