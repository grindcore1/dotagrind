package ru.student.dota.grind

import android.app.Activity
import android.content.Context
import android.os.Bundle
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.ImageView
import android.widget.LinearLayout
import java.io.IOException
import java.lang.ref.WeakReference
import java.util.ArrayDeque
import java.util.concurrent.Executors
import java.util.concurrent.Future
import org.json.JSONException
import ru.student.dota.grind.data.ApiFailure
import ru.student.dota.grind.data.DotaSource
import ru.student.dota.grind.data.HeroBook
import ru.student.dota.grind.data.Library
import ru.student.dota.grind.data.OpenDota
import ru.student.dota.grind.model.Hero
import ru.student.dota.grind.model.Match
import ru.student.dota.grind.model.Stats
import ru.student.dota.grind.ui.Screen
import ru.student.dota.grind.ui.MatchScreens
import ru.student.dota.grind.ui.Screens
import ru.student.dota.grind.ui.Tab
import ru.student.dota.grind.ui.Artwork

class MainActivity : Activity() {
    internal var source: DotaSource = OpenDota()
    private val library by lazy { Library(applicationContext) }
    private val book by lazy { HeroBook(library) }
    private val artwork by lazy { Artwork(applicationContext) }
    private val screens by lazy { Screens(this, book, artwork) }
    private val matchScreens by lazy { MatchScreens(this, book, artwork, ::resolveAvatar) }
    private val history = ArrayDeque<View>()
    private val executor = Executors.newFixedThreadPool(2)
    private val avatarWorkers = Executors.newFixedThreadPool(2)
    private var work: Future<*>? = null
    private var revision = 0L
    private var current: View? = null
    private var tab = Tab.HOME

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        val restored = state?.getString("tab")?.let { name -> Tab.entries.firstOrNull { it.name == name } }
        select(restored ?: Tab.HOME)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("tab", tab.name)
        super.onSaveInstanceState(outState)
    }

    @Deprecated("Activity compatibility callback")
    override fun onBackPressed() {
        if (history.isEmpty()) {
            if (tab == Tab.HOME) super.onBackPressed() else select(Tab.HOME)
            return
        }
        val parent = history.removeLast()
        if (tab == Tab.SAVED && history.isEmpty()) select(Tab.SAVED) else show(parent)
    }

    override fun onDestroy() {
        cancelRequest()
        executor.shutdownNow()
        avatarWorkers.shutdownNow()
        artwork.close()
        super.onDestroy()
    }

    private fun select(destination: Tab) {
        history.clear()
        tab = destination
        val page = screens.shell(tab, null, ::select)
        when (destination) {
            Tab.HOME -> screens.home(page.content, ::search, ::cancelRequest, ::openHero)
            Tab.HEROES -> screens.heroes(page.content, ::openHero)
            Tab.SAVED -> screens.saved(page.content, library.saved()) { match ->
                showMatch(match, "Сохранённая копия OpenDota")
            }
        }
        show(page.root)
    }

    private fun openHero(hero: Hero, rank: Int) {
        detail { zone -> screens.hero(zone, hero, rank) }
    }

    private fun search(input: String, isMatch: Boolean, zone: LinearLayout) {
        hideKeyboard()
        if (input.isBlank()) {
            validation(zone, if (isMatch) "Введите ID матча." else "Введите ник или ID игрока.")
            return
        }
        try {
            when {
                isMatch -> openMatch(Stats.matchId(input))
                input.all { it in '0'..'9' } -> openProfile(Stats.accountId(input))
                input.length < 2 -> validation(zone, "Введите минимум два символа ника.")
                else -> request(zone, { source.search(input) }) { players ->
                    screens.results(zone, players, ::openProfile)
                }
            }
        } catch (error: IllegalArgumentException) {
            validation(zone, error.message ?: "Проверьте ввод.")
        }
    }

    private fun validation(zone: LinearLayout, detail: String) {
        cancelRequest()
        zone.removeAllViews()
        screens.message(zone, "Проверьте запрос", detail)
    }

    private fun openProfile(id: Long) {
        val page = detail()
        request(page.content, { source.profile(id) }) { profile ->
            screens.profile(page.content, profile, ::openMatch)
        }
    }

    private fun openMatch(id: Long) {
        val saved = library.saved().firstOrNull { it.id == id }
        val page = detail()
        request(page.content, {
            try {
                source.match(id) to true
            } catch (error: IOException) {
                (saved ?: throw error) to false
            } catch (error: JSONException) {
                (saved ?: throw error) to false
            }
        }) { (match, fresh) ->
            if (fresh && saved != null) library.refresh(match)
            val provenance = if (fresh) "Публичные данные OpenDota" else "Сохранённая копия OpenDota"
            matchContent(page.content, match, provenance)
        }
    }

    private fun showMatch(match: Match, provenance: String) {
        detail { zone -> matchContent(zone, match, provenance) }
    }

    private fun matchContent(zone: LinearLayout, match: Match, provenance: String) {
        val bookmarked = library.saved().any { it.id == match.id }
        matchScreens.scoreboard(zone, match, provenance, bookmarked, { library.toggle(match) }) { participant ->
            detail { page -> matchScreens.participant(page, match, participant) }
        }
    }

    private fun resolveAvatar(view: ImageView, id: Long) {
        val target = WeakReference(view)
        avatarWorkers.submit {
            val url = try { source.avatar(id) } catch (_: IOException) { "" }
            catch (_: JSONException) { "" }
            if (url.isNotEmpty()) runOnUiThread { target.get()?.let { artwork.show(it, url) } }
        }
    }

    private fun detail(fill: (LinearLayout) -> Unit = {}): Screen {
        current?.let { history.addLast(it) }
        val page = screens.shell(tab, ::onBackPressed, ::select)
        fill(page.content)
        show(page.root)
        return page
    }

    private fun show(page: View) {
        hideKeyboard()
        cancelRequest()
        current = page
        setContentView(page)
        page.requestFocus()
    }

    private fun hideKeyboard() {
        currentFocus?.let { view ->
            (getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager)
                .hideSoftInputFromWindow(view.windowToken, 0)
        }
    }

    private fun <T> request(zone: LinearLayout, operation: () -> T, received: (T) -> Unit) {
        cancelRequest()
        val expected = revision
        zone.removeAllViews()
        screens.message(zone, "Загрузка данных", "Запрос к OpenDota…")
        work = executor.submit {
            val result = try {
                kotlin.Result.success(operation())
            } catch (error: Exception) {
                kotlin.Result.failure(error)
            }
            runOnUiThread {
                if (revision != expected) return@runOnUiThread
                work = null
                zone.removeAllViews()
                result.fold(received) { error ->
                    val detail = when (error) {
                        is ApiFailure -> error.message.orEmpty()
                        is JSONException -> "Не удалось прочитать ответ OpenDota."
                        is IOException -> "Проверьте соединение и повторите запрос."
                        else -> "Не удалось загрузить данные."
                    }
                    screens.message(zone, "Не удалось загрузить", detail)
                    screens.button(zone, "Повторить") { request(zone, operation, received) }
                }
            }
        }
    }

    private fun cancelRequest() {
        revision++
        work?.cancel(true)
        work = null
    }
}
