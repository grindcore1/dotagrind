package ru.student.dota.grind.data

import org.json.JSONArray
import org.json.JSONObject
import ru.student.dota.grind.model.Ability
import ru.student.dota.grind.model.AbilityInfo
import ru.student.dota.grind.model.Hero
import ru.student.dota.grind.model.HeroBuild
import ru.student.dota.grind.model.HeroGuide
import ru.student.dota.grind.model.Item
import ru.student.dota.grind.model.MetaPosition
import ru.student.dota.grind.model.RankStats
import ru.student.dota.grind.model.RankedRate
import ru.student.dota.grind.model.TalentTier

class HeroBook(library: Library) {
    val heroes = library.heroes
    private val snapshot = JSONObject(library.asset("hero_guides.json"))
    val captured = snapshot.getString("captured")
    val meta = snapshot.getJSONArray("meta").objects().map {
        MetaPosition(it.getInt("position"), it.getInt("hero"), it.getInt("matches"), it.getDouble("winrate"))
    }
    private val guides = snapshot.getJSONObject("guides")
    private val immortal = snapshot.getJSONObject("high_mmr")
    private val ids = heroes.associateBy { it.id }
    private val constants by lazy { JSONObject(library.asset("match_constants.json")) }
    private val items by lazy { constants.getJSONObject("items") }
    private val abilities by lazy { constants.getJSONObject("abilities") }
    private val talents by lazy { constants.getJSONObject("talents") }
    private val picksByRank by lazy {
        (0..8).associateWith { rank -> heroes.sumOf { stats(it, rank)?.picks?.toLong() ?: 0L } }
    }

    fun hero(id: Int) = ids[id]

    fun stats(hero: Hero, rank: Int): RankStats? {
        val published = hero.ranks[rank]
        if (rank != 8 || published != null) return published
        val row = immortal.optJSONArray(hero.id.toString()) ?: return null
        return RankStats(row.getInt(0), row.getInt(1))
    }

    fun guide(id: Int): HeroGuide {
        val row = guides.optJSONObject(id.toString()) ?: JSONObject()
        val abilities = row.optJSONArray("abilities").objects().map {
            Ability(it.getString("name"), it.optJSONArray("type").strings(), it.optString("icon"))
        }
        val build = row.optJSONObject("build")?.let {
            HeroBuild(it.getInt("position"), it.getInt("matches"),
                it.optJSONArray("starting").items(), it.optJSONArray("core").items())
        }
        return HeroGuide(abilities, build)
    }

    private fun JSONArray?.items() = objects().map {
        Item(it.getString("name"), it.optString("icon"), it.optInt("count", 1))
    }

    fun rankedRates(hero: Hero): List<RankedRate> = (0..8).map { rank ->
        val stats = stats(hero, rank)
        val totalPicks = picksByRank.getValue(rank)
        val win = stats?.winRatio?.times(100)
        val pick = stats?.picks?.takeIf { totalPicks > 0 }?.times(1_000.0)?.div(totalPicks)
        RankedRate(rank, win, pick)
    }

    fun item(id: Int): Item {
        val row = items.optJSONArray(id.toString())
        return Item(row?.optString(0) ?: "Предмет #" + id, row?.optString(1).orEmpty(), 1)
    }

    fun ability(id: Int): AbilityInfo {
        val row = abilities.optJSONArray(id.toString())
        return AbilityInfo(id, row?.optString(0) ?: "Способность #" + id, row?.optString(1).orEmpty(),
            row?.optBoolean(2) ?: false)
    }

    fun talentTree(heroId: Int): List<TalentTier> {
        val tree = talents.optJSONObject(heroId.toString()) ?: return emptyList()
        return listOf(25, 20, 15, 10).mapNotNull { level ->
            val ids = tree.optJSONArray(level.toString()) ?: return@mapNotNull null
            TalentTier(level, (0 until ids.length()).map { ability(ids.getInt(it)) })
        }
    }

    private fun JSONArray?.objects(): List<JSONObject> = if (this == null) emptyList()
        else (0 until length()).mapNotNull(::optJSONObject)
    private fun JSONArray?.strings(): List<String> = if (this == null) emptyList()
        else (0 until length()).map { optString(it) }.filter { it.isNotBlank() }
}
