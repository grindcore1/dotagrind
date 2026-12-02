package ru.student.dota.grind.data

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import ru.student.dota.grind.model.Equipment
import ru.student.dota.grind.model.Hero
import ru.student.dota.grind.model.Match
import ru.student.dota.grind.model.MatchTrend
import ru.student.dota.grind.model.ParticipantStats
import ru.student.dota.grind.model.TrendPoint
import ru.student.dota.grind.model.Participant
import ru.student.dota.grind.model.Player
import ru.student.dota.grind.model.Profile
import ru.student.dota.grind.model.RecentMatch
import ru.student.dota.grind.model.RankStats
import ru.student.dota.grind.model.Stats
import ru.student.dota.grind.model.WinLoss

object DotaJson {
    fun heroes(raw: String): List<Hero> = JSONArray(raw).objects().mapNotNull { item ->
        val id = item.optInt("id")
        val name = item.clean("localized_name")
        if (id <= 0 || name.isEmpty()) return@mapNotNull null
        val roles = item.optJSONArray("roles")
        val ranked = (1..8).mapNotNull { rank ->
            val picks = item.optInt(rank.toString() + "_pick")
            val wins = item.optInt(rank.toString() + "_win")
            if (picks > 0 && wins in 0..picks) rank to RankStats(picks, wins) else null
        }.toMap().toMutableMap()
        if (ranked.isNotEmpty()) {
            ranked[0] = RankStats(ranked.values.sumOf { it.picks }, ranked.values.sumOf { it.wins })
        }
        Hero(id, name, item.clean("primary_attr"), item.clean("attack_type"),
            List(roles?.length() ?: 0) { i -> roles?.optString(i).orEmpty() }.filter { it.isNotBlank() },
            item.clean("icon").ifEmpty { item.clean("img") }, ranked)
    }.sortedBy { it.name.lowercase() }

    fun search(raw: String): List<Player> = JSONArray(raw).objects().mapNotNull { item ->
        val id = item.optLong("account_id")
        if (id <= 0) null else Player(id, item.clean("personaname").ifEmpty { "Игрок " + id },
            item.avatar())
    }.distinctBy { it.id }.take(20)

    fun profile(id: Long, profileRaw: String, recentRaw: String, overallRaw: String?): Profile {
        val data = JSONObject(profileRaw).checked()
        val details = data.optJSONObject("profile")
        val name = details?.clean("personaname").orEmpty().ifEmpty { "Игрок " + id }
        val matches = JSONArray(recentRaw).objects().mapNotNull { item ->
            val matchId = item.optLong("match_id")
            if (matchId <= 0) return@mapNotNull null
            RecentMatch(matchId, item.optInt("hero_id"), item.optLong("start_time"),
                item.optInt("duration", -1), item.optInt("kills", -1), item.optInt("deaths", -1),
                item.optInt("assists", -1), Stats.result(item.optInt("player_slot", -1), item.boolean("radiant_win")))
        }.distinctBy { it.id }.sortedByDescending { it.startsAt }.take(20)
        val overall = try {
            overallRaw?.let { raw ->
                val scores = JSONObject(raw)
                val wins = scores.optInt("win", -1)
                val losses = scores.optInt("lose", -1)
                if (wins >= 0 && losses >= 0 && wins.toLong() + losses <= Int.MAX_VALUE)
                    WinLoss(wins, losses) else null
            }
        } catch (_: JSONException) {
            null
        }
        return Profile(Player(id, name, details?.avatar().orEmpty()), data.optInt("rank_tier"), matches, overall)
    }

    fun profileAvatar(raw: String): String = JSONObject(raw).optJSONObject("profile")?.avatar().orEmpty()

    fun match(raw: String): Match {
        val data = JSONObject(raw).checked()
        val id = data.optLong("match_id")
        if (id <= 0) throw JSONException("Match ID is missing")
        val rawPlayers = data.optJSONArray("players")?.objects().orEmpty()
        val players = rawPlayers.mapNotNull { item ->
            val radiant = item.radiantSide() ?: return@mapNotNull null
            Participant(item.optInt("hero_id"), item.clean("name").ifEmpty { item.clean("personaname") },
                radiant, item.optInt("kills", -1), item.optInt("deaths", -1), item.optInt("assists", -1),
                item.optInt("gold_per_min", -1), item.optInt("xp_per_min", -1), item.optInt("last_hits", -1),
                item.optLong("account_id"), item.avatar(), readStats(item), readEquipment(item),
                item.optJSONArray("ability_upgrades_arr").numbers().filterNotNull().filter { it > 0 })
        }
        return Match(id, data.team("radiant", "Radiant"), data.team("dire", "Dire"),
            data.boolean("radiant_win"), data.optInt("radiant_score", -1), data.optInt("dire_score", -1),
            data.optLong("start_time"), data.optInt("duration", -1), players,
            trend(data, rawPlayers, "gold", "gold_t"), trend(data, rawPlayers, "xp", "xp_t"),
            data.nonNegative("first_blood_time"))
    }

    private fun readStats(item: JSONObject) = ParticipantStats(
        level = item.nonNegative("level"), netWorth = item.nonNegative("net_worth"),
        heroDamage = item.nonNegative("hero_damage"), towerDamage = item.nonNegative("tower_damage"),
        healing = item.nonNegative("hero_healing"), denies = item.nonNegative("denies"),
        wards = item.nonNegative("obs_placed"), sentries = item.nonNegative("sen_placed"),
        fightParticipation = item.optDouble("teamfight_participation").takeIf { it in 0.0..1.0 },
    )

    private fun readEquipment(item: JSONObject) = Equipment(
        item.slots("item", 6), item.slots("backpack", 3),
        item.nonNegative("item_neutral"), item.nonNegative("item_neutral2"),
    )

    private fun JSONObject.slots(prefix: String, count: Int): List<Int?> =
        List(count) { nonNegative(prefix + "_" + it) }.takeIf { slots -> slots.any { it != null } }.orEmpty()

    private fun JSONObject.radiantSide(): Boolean? = boolean("isRadiant")
        ?: optInt("player_slot", -1).takeIf { it in 0..255 }?.let { it < 128 }

    private fun trend(data: JSONObject, players: List<JSONObject>, type: String, seriesKey: String): MatchTrend {
        val saved = data.optJSONObject(type + "_timeline")
        if (saved != null) {
            val points = saved.optJSONArray("points")?.let { rows ->
                (0 until rows.length()).mapNotNull { index ->
                    val pair = rows.optJSONArray(index) ?: return@mapNotNull null
                    val time = pair.opt(0).integer()?.takeIf { it >= 0 } ?: return@mapNotNull null
                    val value = pair.opt(1).integer() ?: return@mapNotNull null
                    TrendPoint(time, value)
                }.distinctBy { it.seconds }.sortedBy { it.seconds }
            }.orEmpty()
            return MatchTrend(points, saved.optBoolean("from_players"))
        }

        val published = data.optJSONArray("radiant_" + type + "_adv").numbers()
            .mapIndexedNotNull { minute, value -> value?.let { TrendPoint(minute * 60, it) } }
        if (published.size >= 2) return MatchTrend(published)

        val radiant = players.filter { it.radiantSide() == true }
        val dire = players.filter { it.radiantSide() == false }
        if (radiant.isEmpty() || radiant.size != dire.size || radiant.size + dire.size != players.size) {
            return MatchTrend()
        }
        val all = (radiant + dire).map { player ->
            val values = player.optJSONArray(seriesKey).numbers()
            val times = player.optJSONArray("times").numbers()
            values.mapIndexedNotNull { index, value ->
                // OpenDota supplies seconds in times when it uses a non-standard sampling interval.
                val time = if (times.isEmpty()) index * 60 else times.getOrNull(index)
                if (time == null || time < 0 || value == null || value < 0) null else time to value
            }.toMap()
        }
        val points = all.first().keys.filter { time -> all.all { time in it } }.sorted().map { time ->
            val diff = all.take(radiant.size).sumOf { it.getValue(time).toLong() } -
                all.drop(radiant.size).sumOf { it.getValue(time).toLong() }
            TrendPoint(time, diff.coerceIn(Int.MIN_VALUE.toLong(), Int.MAX_VALUE.toLong()).toInt())
        }
        return MatchTrend(points, fromPlayerTotals = points.size >= 2)
    }

    fun exportMatch(match: Match): JSONObject = JSONObject()
        .put("match_id", match.id)
        .put("radiant_name", match.radiantName)
        .put("dire_name", match.direName)
        .put("radiant_win", match.radiantWon ?: JSONObject.NULL)
        .put("radiant_score", match.radiantScore)
        .put("dire_score", match.direScore)
        .put("start_time", match.startsAt)
        .put("duration", match.duration)
        .put("first_blood_time", match.firstBlood)
        .put("gold_timeline", exportTrend(match.goldLead))
        .put("xp_timeline", exportTrend(match.xpLead))
        .put("players", JSONArray(match.participants.map { player ->
            val stats = player.stats
            val equipment = player.equipment
            JSONObject().put("hero_id", player.heroId).put("name", player.name)
                .put("isRadiant", player.radiant).put("kills", player.kills)
                .put("deaths", player.deaths).put("assists", player.assists)
                .put("gold_per_min", player.gpm).put("xp_per_min", player.xpm)
                .put("last_hits", player.lastHits).put("account_id", player.accountId)
                .put("avatar", player.avatar).put("level", stats.level).put("net_worth", stats.netWorth)
                .put("hero_damage", stats.heroDamage).put("tower_damage", stats.towerDamage)
                .put("hero_healing", stats.healing).put("denies", stats.denies)
                .put("obs_placed", stats.wards).put("sen_placed", stats.sentries)
                .put("teamfight_participation", stats.fightParticipation)
                .put("item_neutral", equipment.neutral).put("item_neutral2", equipment.neutralEnhancement)
                .put("ability_upgrades_arr", JSONArray(player.upgrades)).apply {
                    equipment.inventory.forEachIndexed { index, id -> put("item_" + index, id) }
                    equipment.backpack.forEachIndexed { index, id -> put("backpack_" + index, id) }
                }
        }))

    private fun exportTrend(trend: MatchTrend) = JSONObject().put("from_players", trend.fromPlayerTotals)
        .put("points", JSONArray(trend.points.map { JSONArray(listOf(it.seconds, it.value)) }))

    private fun Any?.integer(): Int? = when (this) {
        is Number -> toDouble().let { value ->
            value.toInt().takeIf { value == it.toDouble() }
        }
        is String -> toIntOrNull()
        else -> null
    }

    private fun JSONArray?.numbers(): List<Int?> =
        if (this == null) emptyList() else List(length()) { opt(it).integer() }

    private fun JSONObject.nonNegative(key: String) = opt(key).integer()?.takeIf { it >= 0 }

    private fun JSONArray.objects(): List<JSONObject> = (0 until length()).mapNotNull(::optJSONObject)
    private fun JSONObject.boolean(key: String) = opt(key) as? Boolean
    private fun JSONObject.clean(key: String) = if (isNull(key)) "" else optString(key).trim()
    private fun JSONObject.avatar() = clean("avatarmedium").ifEmpty { clean("avatarfull") }.ifEmpty { clean("avatar") }
    private fun JSONObject.team(prefix: String, fallback: String) =
        optJSONObject(prefix + "_team")?.clean("name").orEmpty()
            .ifEmpty { clean(prefix + "_name") }.ifEmpty { fallback }

    private fun JSONObject.checked(): JSONObject {
        if (clean("error").isNotEmpty()) throw JSONException("OpenDota returned an error")
        return this
    }
}
