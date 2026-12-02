package ru.student.dota.grind.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONException
import ru.student.dota.grind.model.Hero
import ru.student.dota.grind.model.Match

class Library(context: Context) {
    private val assets = context.assets
    private val preferences = context.getSharedPreferences("pulse-library", Context.MODE_PRIVATE)

    val heroes: List<Hero> by lazy { DotaJson.heroes(asset("hero_catalog.json")) }

    fun saved(): List<Match> {
        val rows = try {
            JSONArray(preferences.getString("matches", "[]"))
        } catch (_: JSONException) {
            return emptyList()
        }
        return (0 until rows.length()).mapNotNull { i ->
            val item = rows.optJSONObject(i) ?: return@mapNotNull null
            try {
                DotaJson.match(item.toString())
            } catch (_: JSONException) {
                null
            }
        }
    }

    fun toggle(match: Match): Boolean {
        val current = saved()
        val add = current.none { it.id == match.id }
        val updated = if (add) (listOf(match) + current).take(16) else current.filter { it.id != match.id }
        store(updated)
        return add
    }

    fun refresh(match: Match) {
        val current = saved()
        if (current.any { it.id == match.id }) {
            store(current.map { if (it.id == match.id) match else it })
        }
    }

    private fun store(matches: List<Match>) {
        preferences.edit().putString("matches", JSONArray(matches.map(DotaJson::exportMatch)).toString()).apply()
    }

    internal fun asset(name: String): String = assets.open(name).use(OpenDota::readUtf8)
}
