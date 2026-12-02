package ru.student.dota.grind

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.ImageView
import android.widget.Spinner
import android.widget.ScrollView
import android.widget.TextView
import java.nio.file.Files
import java.nio.file.Path
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.student.dota.grind.data.DotaJson
import ru.student.dota.grind.data.DotaSource
import ru.student.dota.grind.data.HeroBook
import ru.student.dota.grind.data.Library
import ru.student.dota.grind.model.Match
import ru.student.dota.grind.model.Player
import ru.student.dota.grind.model.Profile
import ru.student.dota.grind.model.TrendPoint
import java.util.concurrent.CopyOnWriteArrayList

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DotaGrindFlowTest {
    @Test fun homeShowsFivePositionsAndOnlyOneSearchInput() {
        val (activity, _) = launch()
        shown(activity, "Главная")
        shown(activity, "Мета по позициям")
        assertEquals(1, all(content(activity)) { it is EditText }.size)
        for (index in 1..5) assertNotNull(first(content(activity)) {
            it is TextView && it.text.toString().startsWith("Поз. " + index + " ·")
        })
        assertNull(first(content(activity)) { it is TextView && it.text.contains("демо", ignoreCase = true) })
        capture(activity, "home")
    }

    @Test fun searchesPlayerAndShowsLifetimeStatisticsWithAvatars() {
        val (activity, source) = launch()
        input(activity).setText("Player One")
        click(activity, "Найти игрока")
        await(activity, "Найденные игроки")
        shown(activity, "Player One")
        assertTrue(all(content(activity)) { it is ImageView }.size > 5)
        capture(activity, "players")
        clickCard(activity, "Player One")
        await(activity, "Общий винрейт")
        shown(activity, "Всего матчей")
        shown(activity, "200")
        shown(activity, "55%")
        assertEquals(listOf("search:Player One", "profile:47"), source.calls)
        capture(activity, "profile")
    }

    @Test fun searchesOnlyMatchesInMatchModeAndDisplaysParticipantRows() {
        val (activity, source) = launch()
        changeMode(activity, 1)
        assertEquals(1, all(content(activity)) { it is EditText }.size)
        input(activity).setText("711")
        click(activity, "Найти матч")
        await(activity, "Разбор матча")
        shown(activity, "28")
        shown(activity, "23")
        shown(activity, "Победитель · Radiant")
        shown(activity, "Состав Radiant")
        shown(activity, "Состав Dire")
        assertTrue(all(content(activity)) { it is ImageView }.size >= 4)
        shown(activity, "По сумме заработанного золота игроков")
        shown(activity, "1:30 · Radiant +4 200")
        capture(activity, "match")
        choose(activity, "Динамика матча", 1)
        shown(activity, "3:00 · Dire +2 600")
        capture(activity, "match-xp")
        capture(activity, "scoreboard", "Состав Radiant")
        choose(activity, "Показатель для сравнения", 1)
        shown(activity, "Сравнение команд и героев")
        shown(activity, "По героям")
        capture(activity, "comparison", "Сравнение команд и героев")
        clickCard(activity, "Anti-Mage")
        shown(activity, "Карточка участника")
        shown(activity, "32 540")
        shown(activity, "Предметы к концу матча")
        shown(activity, "Прокачанные способности")
        shown(activity, "Mana Break")
        shown(activity, "Порядок вложения очков")
        shown(activity, "Древо талантов")
        val talent = all(content(activity)) { it.contentDescription == "Выбранный талант · -1s Blink Cooldown" }
        assertEquals(1, talent.size)
        val item = requireNotNull(first(content(activity)) { it.contentDescription == "Blink Dagger" })
        assertTrue(item.performClick())
        shown(activity, "Blink Dagger")
        assertEquals(listOf("match:711"), source.calls)
        capture(activity, "participant")
        capture(activity, "participant-items", "Предметы к концу матча")
        capture(activity, "participant-talents", "Древо талантов")
    }

    @Test fun parsesSparseGoldAndRestoresAdvancedStatsFromSavedCopy() {
        val raw = """{"match_id":55,"radiant_gold_adv":[0,null,"300",-200],"players":[
            {"hero_id":1,"player_slot":0,"net_worth":20500,"item_0":1,"item_1":0,
             "item_neutral":1605,"ability_upgrades_arr":[5003,6012],"teamfight_participation":0.45},
            {"hero_id":2,"player_slot":128,"net_worth":19000}]}"""
        val match = DotaJson.match(raw)
        assertEquals(listOf(TrendPoint(0, 0), TrendPoint(120, 300), TrendPoint(180, -200)), match.goldLead.points)
        assertFalse(match.goldLead.fromPlayerTotals)
        assertFalse(match.xpLead.available)
        assertEquals(match, DotaJson.match(DotaJson.exportMatch(match).toString()))
    }

    @Test fun returnsNoTimelineForIncompleteTeamSeries() {
        val match = DotaJson.match("""{"match_id":56,"players":[
            {"hero_id":1,"player_slot":0,"net_worth":14500,"gold_t":[0,150,300]},
            {"hero_id":2,"player_slot":128,"net_worth":15000,"gold_t":null}]}""")
        assertFalse(match.goldLead.available)
        assertEquals(14500, match.participants.first().stats.netWorth)
        assertEquals(15000, match.participants.last().stats.netWorth)
    }

    @Test fun showsFinalNetWorthWhenTheReplayHasNoTimeline() {
        val (activity, _) = launch()
        changeMode(activity, 1)
        input(activity).setText("712")
        click(activity, "Найти матч")
        await(activity, "Разбор матча")
        shown(activity, "OpenDota не прислала ход матча по золоту.")
        shown(activity, "Итог по нетворсу · Dire +500")
    }

    @Test fun rejectsInvalidMatchWithoutSearchingPlayers() {
        val (activity, source) = launch()
        click(activity, "Найти игрока")
        shown(activity, "Введите ник или ID игрока.")
        changeMode(activity, 1)
        input(activity).setText("0")
        click(activity, "Найти матч")
        shown(activity, "Проверьте ID.")
        assertTrue(source.calls.isEmpty())
    }

    @Test fun opensFivePartHeroCardAndAppliesRankFilter() {
        val (activity, _) = launch()
        click(activity, "Герои")
        val rank = first(content(activity)) { it is Spinner && it.contentDescription == "Ранг" } as Spinner
        rank.setSelection(2)
        layout(activity)
        input(activity).setText("anti-m")
        layout(activity)
        assertTrue((rank.selectedItem as String).contains("Страж"))
        capture(activity, "heroes")
        clickCard(activity, "Anti-Mage")
        shown(activity, "Винрейт · Страж")
        shown(activity, "Способности")
        shown(activity, "Mana Break")
        shown(activity, "Пассивная")
        shown(activity, "Рейтинговые показатели")
        shown(activity, "Доля побед среди матчей на герое")
        assertNull(first(content(activity)) { it is TextView && it.text == "Контрпики" })
        shown(activity, "Стартовый закуп")
        shown(activity, "Базовый билд")
        capture(activity, "hero")
        capture(activity, "hero-winrate", "Рейтинговые показатели")
        choose(activity, "Диаграмма героя", 1)
        shown(activity, "Доля матчей, в которых выбрали героя")
        capture(activity, "hero-pickrate", "Рейтинговые показатели")
        capture(activity, "hero-build", "Стартовый закуп")
    }

    @Test fun hasDataForAllHeroesAndEveryMetaPosition() {
        val environment = RuntimeEnvironment.getApplication()
        val book = HeroBook(Library(environment))
        assertEquals(5, book.meta.size)
        assertEquals((1..5).toList(), book.meta.map { it.position })
        assertEquals(127, book.heroes.size)
        for (hero in book.heroes) {
            val guide = book.guide(hero.id)
            assertFalse(guide.abilities.isEmpty())
            assertEquals(4, book.talentTree(hero.id).size)
            val allRanks = book.rankedRates(hero)
            assertEquals(9, allRanks.size)
            assertTrue(requireNotNull(allRanks.first().pickRate) in 0.0..100.0)
            assertTrue(requireNotNull(allRanks.first().winRate) in 0.0..100.0)
            assertTrue(requireNotNull(guide.build).starting.isNotEmpty())
            assertTrue(requireNotNull(guide.build).core.isNotEmpty())
            assertNotNull(book.stats(hero, 0))
            assertNotNull(book.stats(hero, 8))
        }
        assertFalse(environment.assets.list("")!!.contains("demo_match.json"))
    }

    @Test fun savesMatchOfflineAndRetainsAccuratePublicAvatars() {
        val (activity, _) = launch()
        changeMode(activity, 1)
        input(activity).setText("711")
        click(activity, "Найти матч")
        await(activity, "Сохранить офлайн")
        click(activity, "Сохранить офлайн")
        click(activity, "Избранное")
        shown(activity, "Radiant — Dire")
        capture(activity, "saved")
        val saved = Library(activity.applicationContext).saved().single()
        assertTrue(saved.participants.any { it.avatar.contains("steamstatic") })
        assertEquals(32540, saved.participants.first().stats.netWorth)
        assertTrue(saved.goldLead.fromPlayerTotals)
        assertEquals(listOf(1, 145, 0, 0, 0, 0), saved.participants.first().equipment.inventory)
        clickCard(activity, "Radiant — Dire")
        shown(activity, "Первая кровь 2:08 · Сохранённая копия OpenDota")
        click(activity, "Удалить из избранного")
        click(activity, "‹ Назад")
        shown(activity, "Здесь пока пусто")
    }

    private fun launch(): Pair<MainActivity, Fixture> {
        val controller = Robolectric.buildActivity(MainActivity::class.java)
        val activity = controller.get()
        val source = Fixture()
        activity.source = source
        controller.setup()
        layout(activity)
        return activity to source
    }

    private class Fixture : DotaSource {
        val calls = CopyOnWriteArrayList<String>()
        private val photo = "https://avatars.steamstatic.com/1c2143b6f5d6d74f9941d35fdb2556cf0dd0605b.jpg"
        override fun search(query: String): List<Player> {
            calls.add("search:" + query)
            return listOf(Player(47, "Player One", photo))
        }

        override fun profile(id: Long): Profile {
            calls.add("profile:" + id)
            return DotaJson.profile(id, """{"profile":{"personaname":"Player One","avatarmedium":"$photo"},"rank_tier":34}""",
                """[{"match_id":711,"kill":3,"kills":3,"deaths":4,"assists":5,"hero_id":1,"player_slot":0,"radiant_win":true}]""",
                """{"win":110,"lose":90}""")
        }

        override fun match(id: Long): Match {
            calls.add("match:" + id)
            if (id == 712L) return DotaJson.match("""{"match_id":712,"players":[
                {"hero_id":1,"player_slot":0,"net_worth":14500},
                {"hero_id":2,"player_slot":128,"net_worth":15000}]}""")
            return DotaJson.match("""{"match_id":711,"radiant_score":28,"dire_score":23,"radiant_win":true,
                "duration":2391,"first_blood_time":128,"radiant_xp_adv":[0,420,120,-2600],
                "players":[{"hero_id":1,"personaname":"Player One","player_slot":0,"account_id":47,
                    "avatar":"$photo","kills":3,"deaths":4,"assists":5,"gold_per_min":620,"xp_per_min":719,
                    "times":[0,30,60,90],"gold_t":[0,530,880,5400],
                    "net_worth":32540,"level":24,"hero_damage":41030,"tower_damage":5310,"hero_healing":0,
                    "last_hits":308,"denies":12,"obs_placed":1,"sen_placed":0,"teamfight_participation":0.5,
                    "item_0":1,"item_1":145,"item_2":0,"item_3":0,"item_4":0,"item_5":0,
                    "backpack_0":44,"item_neutral":1605,"item_neutral2":1584,
                    "ability_upgrades_arr":[5003,5004,5003,5004,5003,5006,5003,5004,5004,6012,5006]},
                    {"hero_id":2,"player_slot":128,"personaname":"Player Two","kills":6,"deaths":2,"assists":3,
                    "times":[0,30,60,90],"gold_t":[0,205,1000,1200],"gold_per_min":512,"xp_per_min":627,
                    "net_worth":22120,"level":21,"hero_damage":23500,"tower_damage":3670,"hero_healing":540,
                    "last_hits":197,"denies":5,"item_0":1,"item_1":90,"item_2":0}]}""")
        }
        override fun avatar(id: Long): String = photo
    }

    private fun changeMode(activity: MainActivity, index: Int) = choose(activity, "Тип поиска", index)

    private fun choose(activity: MainActivity, label: String, index: Int) {
        val selector = first(content(activity)) { it is Spinner && it.contentDescription == label } as Spinner
        selector.setSelection(index)
        layout(activity)
    }

    private fun input(activity: MainActivity) = first(content(activity)) { it is EditText } as EditText
    private fun content(activity: MainActivity): View = activity.findViewById(android.R.id.content)
    private fun shown(activity: MainActivity, text: String): View =
        requireNotNull(first(content(activity)) { it is TextView && it !is EditText && it.text.toString() == text }) { text }

    private fun await(activity: MainActivity, text: String) {
        repeat(150) {
            shadowOf(Looper.getMainLooper()).idle()
            if (first(content(activity)) { it is TextView && it !is EditText && it.text.toString() == text } != null) return
            Thread.sleep(12)
        }
        shown(activity, text)
    }

    private fun click(activity: MainActivity, text: String) {
        assertTrue(shown(activity, text).performClick())
        layout(activity)
    }

    private fun clickCard(activity: MainActivity, value: String) {
        var node: View? = shown(activity, value)
        while (node != null && !node.hasOnClickListeners()) node = node.parent as? View
        assertTrue(requireNotNull(node) { value }.performClick())
        layout(activity)
    }

    private fun first(view: View, predicate: (View)->Boolean): View? {
        if (predicate(view)) return view
        if (view is ViewGroup) for (i in 0 until view.childCount) {
            first(view.getChildAt(i), predicate)?.let { return it }
        }
        return null
    }

    private fun all(view: View, predicate: (View)->Boolean): List<View> {
        val own = if (predicate(view)) listOf(view) else emptyList()
        return if (view is ViewGroup) own + (0 until view.childCount).flatMap { all(view.getChildAt(it), predicate) }
            else own
    }

    private fun layout(activity: MainActivity) {
        shadowOf(Looper.getMainLooper()).idle()
        val root = content(activity)
        root.measure(View.MeasureSpec.makeMeasureSpec(412, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(820, View.MeasureSpec.EXACTLY))
        root.layout(0, 0, 412, 820)
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun capture(activity: MainActivity, name: String, scrollTo: String? = null) {
        val directory = System.getProperty("dotagrind.screens").orEmpty()
        if (directory.isBlank()) return
        val root = content(activity)
        repeat(15) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(80)
        }
        layout(activity)
        if (scrollTo != null) {
            val scroll = first(root) { it is ScrollView } as ScrollView
            scroll.scrollTo(0, 0)
            val view = shown(activity, scrollTo)
            val bounds = Rect(0, 0, view.width, view.height)
            scroll.offsetDescendantRectToMyCoords(view, bounds)
            scroll.scrollTo(0, (bounds.top - 15).coerceAtLeast(0))
            shadowOf(Looper.getMainLooper()).idle()
        }
        val screenshot = Bitmap.createBitmap(412, 820, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(screenshot))
        Files.createDirectories(Path.of(directory))
        Files.newOutputStream(Path.of(directory, name + ".png")).use {
            assertTrue(screenshot.compress(Bitmap.CompressFormat.PNG, 100, it))
        }
    }
}
