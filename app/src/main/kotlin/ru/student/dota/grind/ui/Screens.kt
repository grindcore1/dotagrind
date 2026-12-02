package ru.student.dota.grind.ui

import android.content.Context
import android.view.Gravity
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.TextView
import android.text.InputType
import android.view.inputmethod.EditorInfo
import ru.student.dota.grind.data.HeroBook
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import ru.student.dota.grind.model.Hero
import ru.student.dota.grind.model.Item
import ru.student.dota.grind.model.Match
import ru.student.dota.grind.model.Player
import ru.student.dota.grind.model.Profile
import ru.student.dota.grind.model.RecentMatch
import ru.student.dota.grind.model.Result
import ru.student.dota.grind.model.Stats

internal enum class Tab(val title: String) {
    HOME("Главная"), HEROES("Герои"), SAVED("Избранное")
}

internal data class Screen(val root: LinearLayout, val content: LinearLayout)

internal class Screens(
    private val context: Context,
    private val book: HeroBook,
    private val artwork: Artwork,
) {
    fun shell(tab: Tab, back: (() -> Unit)?, select: (Tab) -> Unit): Screen {
        val root = Ui.column(context).apply {
            setBackgroundColor(Ui.background)
            isFocusableInTouchMode = true
        }
        val header = Ui.row(context)
        Ui.padding(header, 19, 3)
        if (back == null) {
            val label = Ui.text(context, "DotaGrind", 15, Ui.lime, true)
            label.letterSpacing = .13f
            header.addView(label)
        } else {
            header.addView(Ui.button(context, "‹ Назад").apply { setOnClickListener { back() } })
        }
        Ui.add(root, header, 8)

        val content = Ui.column(context)
        Ui.padding(content, 19, 13)
        val scroll = ScrollView(context).apply {
            isFillViewport = true
            addView(content)
        }
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        val navigation = Ui.row(context)
        Ui.padding(navigation, 11, 6)
        for (destination in Tab.entries) {
            val key = Ui.button(context, destination.title, tab == destination)
            key.isSelected = tab == destination
            key.setOnClickListener { select(destination) }
            Ui.weight(navigation, key, if (destination == Tab.HOME) 0 else 6)
        }
        Ui.add(root, navigation)
        return Screen(root, content)
    }

    fun home(parent: LinearLayout, find: (String, Boolean, LinearLayout) -> Unit,
             reset: () -> Unit, openHero: (Hero, Int) -> Unit) {
        title(parent, "Главная", "Статистика Dota 2")
        val fields = Ui.card(context)
        val results = Ui.column(context)
        val row = Ui.row(context)
        val field = Ui.input(context, "Ник или ID игрока")
        val selector = spinner(listOf("Игрок", "Матч"), "Тип поиска").apply {
            setPadding(Ui.dp(context, 8), 0, Ui.dp(context, 26), 0)
        }
        Ui.weight(row, field)
        val size = LinearLayout.LayoutParams(-2, Ui.dp(context, 50)).apply {
            width = Ui.dp(context, 108)
            marginStart = Ui.dp(context, 7)
        }
        row.addView(selector, size)
        Ui.add(fields, row)
        var matchMode = false
        val submit = Ui.button(context, "Найти игрока", true)
        selector.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(p: AdapterView<*>?, view: View?, position: Int, id: Long) {
                val match = position == 1
                if (match == matchMode) return
                matchMode = match
                field.inputType = if (match) InputType.TYPE_CLASS_NUMBER else InputType.TYPE_CLASS_TEXT
                field.setSingleLine(true)
                field.imeOptions = EditorInfo.IME_ACTION_SEARCH
                field.hint = if (match) "ID матча" else "Ник или ID игрока"
                submit.text = if (match) "Найти матч" else "Найти игрока"
                results.removeAllViews()
                reset()
            }
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }
        val action = { find(field.text.toString().trim(), selector.selectedItemPosition == 1, results) }
        submit.setOnClickListener { action() }
        field.setOnEditorActionListener { _, _, _ -> action(); true }
        Ui.add(fields, submit, 8)
        Ui.add(parent, fields, 13)
        Ui.add(parent, results)

        subtitle(parent, "Мета по позициям")
        Ui.add(parent, Ui.text(context, "Рейтинговые игры высокого MMR · " + book.captured, 13, Ui.quiet), 3)
        book.meta.forEach { entry ->
            val hero = book.hero(entry.heroId) ?: return@forEach
            val label = "Поз. " + entry.position + " · " + positions[entry.position - 1]
            val statistics = String.format(java.util.Locale.forLanguageTag("ru"), "%.1f%%", entry.winRate)
            listItem(parent, hero.name, label + " · " + statistics + " · " + entry.matches + " игр",
                image = hero.icon) { openHero(hero, 0) }
        }
        Ui.add(parent, Ui.text(context, "Мета и билды · Dota2ProTracker", 13, Ui.quiet), 13)
    }

    fun results(parent: LinearLayout, players: List<Player>, open: (Long) -> Unit) {
        parent.removeAllViews()
        if (players.isEmpty()) {
            message(parent, "Игроки не найдены", "Попробуйте другой ник или введите ID игрока.")
            return
        }
        subtitle(parent, "Найденные игроки")
        players.forEach { player ->
            listItem(parent, player.name, "ID " + player.id, image = player.avatar) { open(player.id) }
        }
    }

    fun profile(parent: LinearLayout, profile: Profile, open: (Long) -> Unit) {
        headingWithPortrait(parent, profile.player.name,
            "ID " + profile.player.id + " · " + Stats.rank(profile.rank), profile.player.avatar)
        val scores = profile.lifetime
        val overview = Ui.row(context)
        Ui.weight(overview, metric(scores?.total?.toString() ?: "—", "Всего матчей"))
        Ui.weight(overview, metric(scores?.let { Stats.percentage(it.wins, it.total) } ?: "—", "Общий винрейт"), 9)
        Ui.add(parent, overview, 16)
        val breakdown = scores?.let { it.wins.toString() + " побед · " + it.losses + " поражений" }
            ?: "Общая статистика недоступна"
        Ui.add(parent, Ui.text(context, breakdown + " · По данным OpenDota", 13, Ui.quiet), 7)
        subtitle(parent, "Последние матчи")
        val filters = Ui.row(context)
        val list = Ui.column(context)
        val chips = listOf(null to "Все", Result.WIN to "Победы", Result.LOSS to "Поражения")
        val controls = mutableListOf<Button>()
        fun filter(selected: Result?) {
            controls.forEachIndexed { index, button ->
                val active = chips[index].first == selected
                button.isSelected = active
                button.setTextColor(if (active) Ui.lime else Ui.ink)
            }
            list.removeAllViews()
            val matches = profile.matches.filter { selected == null || it.result == selected }
            if (matches.isEmpty()) {
                message(list, "Матчей нет", "История может быть закрыта, недоступна или пуста для этого фильтра.")
            }
            matches.forEach { recent(list, it, open) }
        }
        chips.forEachIndexed { index, (result, label) ->
            val chip = Ui.button(context, label).apply { setOnClickListener { filter(result) } }
            controls += chip
            Ui.weight(filters, chip, if (index == 0) 0 else 6)
        }
        Ui.add(parent, filters, 8)
        Ui.add(parent, list)
        filter(null)
    }

    fun heroes(parent: LinearLayout, open: (Hero, Int) -> Unit) {
        title(parent, "Каталог героев", "Публичные рейтинговые матчи")
        val query = Ui.input(context, "Найти героя по имени", live = true)
        Ui.add(parent, query, 10)
        val controls = Ui.row(context)
        val rank = spinner(ranks, "Ранг")
        val order = spinner(listOf("По винрейту", "По числу матчей", "По имени"), "Сортировка")
        Ui.weight(controls, rank)
        Ui.weight(controls, order, 7)
        Ui.add(parent, controls, 4)
        val attr = spinner(attributes.values.toList(), "Атрибут героя")
        Ui.add(parent, attr)
        val list = Ui.column(context)
        Ui.add(parent, list)

        fun render() {
            list.removeAllViews()
            val key = query.text.toString().trim()
            val bracket = rank.selectedItemPosition.coerceIn(0, ranks.lastIndex)
            val attribute = attributes.keys.elementAt(attr.selectedItemPosition.coerceAtLeast(0))
            val filtered = book.heroes.filter {
                (attribute == "" || it.attribute == attribute) && it.name.contains(key, ignoreCase = true)
            }
            val sorted = when (order.selectedItemPosition) {
                1 -> filtered.sortedByDescending { book.stats(it, bracket)?.picks ?: -1 }
                2 -> filtered
                else -> filtered.sortedWith(compareByDescending<Hero> { book.stats(it, bracket)?.winRatio ?: -1.0 }
                    .thenByDescending { book.stats(it, bracket)?.picks ?: 0 })
            }
            val source = if (bracket == 8) "Высокий MMR · Dota2ProTracker"
                else "OpenDota · " + book.captured
            Ui.add(list, Ui.text(context, "Героев: " + sorted.size + " · " + source, 13, Ui.quiet), 4)
            sorted.forEach { hero ->
                val stat = book.stats(hero, bracket)
                val details = if (stat == null) "нет выборки"
                    else Stats.percentage(stat.wins, stat.picks) + " · " + stat.picks + " пиков"
                listItem(list, hero.name, attribute(hero.attribute) + " · " + details, image = hero.icon) {
                    open(hero, bracket)
                }
            }
            if (sorted.isEmpty()) message(list, "Герои не найдены", "Измените имя или атрибут.")
        }

        val choice = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(p: AdapterView<*>?, v: View?, position: Int, id: Long) = render()
            override fun onNothingSelected(p: AdapterView<*>?) = Unit
        }
        listOf(rank, order, attr).forEach { it.onItemSelectedListener = choice }
        query.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = render()
            override fun afterTextChanged(s: android.text.Editable?) = Unit
        })
        render()
    }

    fun hero(parent: LinearLayout, hero: Hero, rank: Int) {
        val attack = when (hero.attack) {
            "Melee" -> "Ближний бой"
            "Ranged" -> "Дальний бой"
            else -> "Тип атаки неизвестен"
        }
        headingWithPortrait(parent, hero.name, attribute(hero.attribute) + " · " + attack, hero.icon)
        val count = book.stats(hero, rank)
        val overview = Ui.row(context)
        Ui.weight(overview, metric(count?.let { Stats.percentage(it.wins, it.picks) } ?: "—", "Винрейт · " + ranks[rank]))
        Ui.weight(overview, metric(count?.picks?.toString() ?: "—", "Пиков"), 8)
        Ui.add(parent, overview, 15)
        val guide = book.guide(hero.id)

        subtitle(parent, "Способности")
        guide.abilities.forEach { ability ->
            val type = ability.type.map { abilityTypes[it] ?: it }.joinToString(" · ").ifBlank { "Тип не указан" }
            detailRow(parent, ability.name, type, ability.icon, innateIcon)
        }
        if (guide.abilities.isEmpty()) message(parent, "Способности недоступны")

        rankedCharts(parent, hero, rank)

        val build = guide.build
        subtitle(parent, "Стартовый закуп")
        if (build == null) {
            message(parent, "Закуп и билд недоступны", "Пока нет подходящей рейтинговой выборки.")
            return
        }
        val label = "Поз. " + build.position + " · " + build.sample + " игр в выборке высокого MMR"
        Ui.add(parent, Ui.text(context, label, 13, Ui.quiet), 5)
        showItems(parent, build.starting)
        subtitle(parent, "Базовый билд")
        Ui.add(parent, Ui.text(context, "Частые предметы в финальном инвентаре", 13, Ui.quiet), 5)
        showItems(parent, build.core)
    }

    private fun rankedCharts(parent: LinearLayout, hero: Hero, selectedRank: Int) {
        subtitle(parent, "Рейтинговые показатели")
        val card = Ui.card(context)
        val choice = spinner(listOf("Винрейт", "Пикрейт"), "Диаграмма героя")
        Ui.add(card, choice)
        val figures = Ui.column(context)
        Ui.add(card, figures)
        val values = book.rankedRates(hero)
        fun render() {
            figures.removeAllViews()
            val picks = choice.selectedItemPosition == 1
            val numbers = values.map { if (picks) it.pickRate else it.winRate }
            val scale = if (picks) ((numbers.filterNotNull().maxOrNull() ?: 0.0) / 5)
                .let { kotlin.math.ceil(it).times(5).coerceIn(5.0, 100.0) } else 100.0
            val caption = if (picks) "Доля матчей, в которых выбрали героя"
                else "Доля побед среди матчей на герое"
            Ui.add(figures, Ui.text(context, caption, 13, Ui.quiet), 4)
            Ui.add(figures, Ui.text(context, "Шкала · 0–" + scale.toInt() + "%", 12, Ui.quiet), 3)
            values.forEachIndexed { index, entry ->
                val value = numbers[index]
                val highlighted = entry.rank == selectedRank
                val label = ranks[entry.rank] + if (entry.rank == 8) " · высокий MMR" else ""
                Ui.add(figures, Ui.text(context, label + " · " + Ui.percent(value), 13,
                    if (highlighted) Ui.lime else Ui.ink, highlighted), 8)
                Ui.add(figures, HorizontalBar(context, value?.div(scale),
                    if (highlighted) Ui.lime else if (picks) Ui.aqua else Ui.quiet), 3)
            }
            Ui.add(figures, Ui.text(context, if (picks)
                "Оценка по сумме пиков из расчёта 10 героев на игру. Титан — отдельный срез Dota2ProTracker."
                else "OpenDota · " + book.captured + ". Титан — отдельный срез Dota2ProTracker.", 12, Ui.quiet), 9)
        }
        choice.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(p: AdapterView<*>?, v: View?, position: Int, id: Long) = render()
            override fun onNothingSelected(p: AdapterView<*>?) = Unit
        }
        render()
        Ui.add(parent, card, 8)
    }

    private fun showItems(parent: LinearLayout, items: List<Item>) {
        items.forEach { item ->
            val name = item.name + if (item.count > 1) " ×" + item.count else ""
            detailRow(parent, name, "", item.icon)
        }
    }

    private fun headingWithPortrait(parent: LinearLayout, label: String, detail: String, img: String) {
        val header = Ui.row(context)
        header.addView(portrait(img, label, 56).first)
        val text = Ui.column(context)
        title(text, label, detail)
        Ui.weight(header, text, 12)
        Ui.add(parent, header)
    }

    private fun spinner(values: List<String>, accessibleName: String) = Spinner(context).apply {
        val adapter = ArrayAdapter(context, android.R.layout.simple_spinner_item, values)
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        this.adapter = adapter
        minimumHeight = Ui.dp(context, 48)
        contentDescription = accessibleName
    }

    private fun portrait(source: String, fallback: String, size: Int, backup: String = "") =
        Ui.portrait(context, artwork, source, fallback, size, backup)

    private fun detailRow(parent: LinearLayout, title: String, detail: String, image: String, backup: String = "") {
        val row = Ui.row(context).apply {
            background = Ui.panel(context)
            Ui.padding(this, 12, 9)
        }
        row.addView(portrait(image, title, 46, backup).first)
        val labels = Ui.column(context)
        Ui.add(labels, Ui.text(context, title, 16, Ui.ink, true))
        if (detail.isNotEmpty()) Ui.add(labels, Ui.text(context, detail, 13, Ui.quiet), 3)
        Ui.weight(row, labels, 10)
        Ui.add(parent, row, 6)
    }

    fun saved(parent: LinearLayout, matches: List<Match>, open: (Match) -> Unit) {
        title(parent, "Избранные матчи", "Сохранённые разборы доступны офлайн")
        if (matches.isEmpty()) {
            message(parent, "Здесь пока пусто", "Откройте матч и нажмите «Сохранить офлайн».")
        }
        matches.forEach { match ->
            listItem(parent, match.radiantName + " — " + match.direName,
                "#" + match.id + " · " + Stats.display(match.radiantScore) + " : " + Stats.display(match.direScore)) {
                open(match)
            }
        }
    }

    fun message(parent: LinearLayout, headline: String, detail: String = "") {
        val card = Ui.card(context)
        Ui.add(card, Ui.text(context, headline, 16, Ui.ink, true))
        if (detail.isNotEmpty()) Ui.add(card, Ui.text(context, detail, 14, Ui.quiet), 4)
        Ui.add(parent, card, 9)
    }

    fun button(parent: LinearLayout, label: String, primary: Boolean = false, action: () -> Unit) {
        Ui.add(parent, Ui.button(context, label, primary).apply { setOnClickListener { action() } }, 8)
    }

    private fun title(parent: LinearLayout, label: String, detail: String) {
        Ui.add(parent, Ui.text(context, label, 32, Ui.ink, true))
        Ui.add(parent, Ui.text(context, detail, 15, Ui.quiet), 3)
    }

    private fun subtitle(parent: LinearLayout, label: String) {
        Ui.add(parent, Ui.text(context, label, 19, Ui.ink, true), 17)
    }

    private fun metric(value: String, label: String, color: Int = Ui.lime) = Ui.card(context).apply {
        Ui.add(this, Ui.text(context, value, 27, color, true))
        Ui.add(this, Ui.text(context, label, 13, Ui.quiet), 2)
    }

    private fun recent(parent: LinearLayout, match: RecentMatch, open: (Long) -> Unit) {
        val outcome = when (match.result) {
            Result.WIN -> "Победа"
            Result.LOSS -> "Поражение"
            Result.UNKNOWN -> "Исход неизвестен"
        }
        val color = when (match.result) {
            Result.WIN -> Ui.lime
            Result.LOSS -> Ui.coral
            Result.UNKNOWN -> Ui.quiet
        }
        listItem(parent, heroName(match.heroId),
            Stats.date(match.startsAt) + " · " + Stats.duration(match.duration) +
                " · " + Stats.kda(match.kills, match.deaths, match.assists),
            outcome, color, book.hero(match.heroId)?.icon.orEmpty()) { open(match.id) }
    }

    private fun listItem(parent: LinearLayout, title: String, detail: String, status: String = "",
                         color: Int = Ui.quiet, image: String? = null, open: () -> Unit) {
        val surface = Ui.row(context).apply {
            isFocusable = true
            background = Ui.panel(context)
            Ui.padding(this, 13, 11)
            setOnClickListener { open() }
        }
        if (image != null) surface.addView(portrait(image, title, 44).first)
        val labels = Ui.column(context)
        Ui.add(labels, Ui.text(context, title, 17, Ui.ink, true))
        Ui.add(labels, Ui.text(context, detail, 13, Ui.quiet), 3)
        if (status.isNotEmpty()) Ui.add(labels, Ui.text(context, status, 13, color, true), 3)
        Ui.weight(surface, labels, if (image == null) 0 else 10)
        Ui.add(parent, surface, 8)
    }

    private fun heroName(id: Int) = book.hero(id)?.name ?: if (id > 0) "Герой " + id else "Герой неизвестен"
    private fun attribute(key: String) = attributes[key] ?: "Атрибут неизвестен"

    companion object {
        private val ranks = listOf("Все ранги", "Рекрут", "Страж", "Рыцарь", "Герой",
            "Легенда", "Властелин", "Божество", "Титан")
        private val positions = listOf("керри", "мид", "оффлейн", "саппорт", "фулл-саппорт")
        private const val innateIcon = "/apps/dota2/images/dota_react/icons/innate_icon.png"
        private val abilityTypes = mapOf("Passive" to "Пассивная", "Unit Target" to "На цель",
            "Point Target" to "На точку", "No Target" to "Без цели", "Channeled" to "Прерываемая",
            "Toggle" to "Переключаемая", "Autocast" to "Автоприменение", "Aura" to "Аура",
            "Instant Cast" to "Мгновенное применение", "AOE" to "По области",
            "Vector Targeting" to "Направление", "Attack Modifier" to "Модификатор атаки")
        private val attributes = linkedMapOf("" to "Все атрибуты", "str" to "Сила",
            "agi" to "Ловкость", "int" to "Интеллект", "all" to "Универсал")
    }
}
