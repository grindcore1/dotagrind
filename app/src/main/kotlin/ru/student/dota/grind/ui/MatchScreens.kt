package ru.student.dota.grind.ui

import android.content.Context
import android.view.Gravity
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import ru.student.dota.grind.R
import ru.student.dota.grind.data.HeroBook
import ru.student.dota.grind.model.AbilityInfo
import ru.student.dota.grind.model.Match
import ru.student.dota.grind.model.Participant
import ru.student.dota.grind.model.Stats
import ru.student.dota.grind.model.TrendPoint
import kotlin.math.abs

internal class MatchScreens(
    private val context: Context,
    private val book: HeroBook,
    private val artwork: Artwork,
    private val resolveAvatar: (ImageView, Long) -> Unit,
) {
    fun scoreboard(parent: LinearLayout, match: Match, provenance: String, isSaved: Boolean,
                   save: () -> Boolean, open: (Participant) -> Unit) {
        heading(parent, "Разбор матча", "#" + match.id + " · " + Stats.duration(match.duration) + " · " + Stats.date(match.startsAt))
        val score = Ui.card(context)
        val scores = Ui.row(context)
        Ui.weight(scores, metric(Stats.display(match.radiantScore), match.radiantName, Ui.aqua))
        Ui.weight(scores, metric(Stats.display(match.direScore), match.direName, Ui.coral), 8)
        Ui.add(score, scores)
        val winner = when (match.radiantWon) {
            true -> "Победитель · " + match.radiantName
            false -> "Победитель · " + match.direName
            null -> "Результат недоступен"
        }
        Ui.add(score, Ui.text(context, winner, 16, Ui.lime, true), 8)
        val facts = listOfNotNull(match.firstBlood?.let { "Первая кровь " + Stats.duration(it) }, provenance)
        Ui.add(score, Ui.text(context, facts.joinToString(" · "), 13, Ui.quiet), 4)
        val saveButton = Ui.button(context, bookmarkText(isSaved), true)
        saveButton.setOnClickListener { saveButton.text = bookmarkText(save()) }
        Ui.add(score, saveButton, 10)
        Ui.add(parent, score, 12)

        val economy = trend(match)
        val compositions = Ui.column(context)
        val comparisons = Ui.column(context)
        if (match.participants.isNotEmpty()) {
            val controls = Ui.row(context)
            Ui.weight(controls, Ui.button(context, "Составы").apply {
                setOnClickListener { jump(parent, compositions) }
            })
            Ui.weight(controls, Ui.button(context, "Сравнение").apply {
                setOnClickListener { jump(parent, comparisons) }
            }, 8)
            Ui.add(parent, controls, 8)
        }
        Ui.add(parent, economy, 12)
        if (match.participants.isEmpty()) {
            Ui.add(parent, Ui.text(context, "Составы недоступны", 17, Ui.quiet), 12)
            return
        }
        team(compositions, teamTitle("Radiant", match.radiantName), match, true, open)
        team(compositions, teamTitle("Dire", match.direName), match, false, open)
        Ui.add(parent, compositions, 18)
        comparison(comparisons, match)
        Ui.add(parent, comparisons, 18)
    }

    private fun trend(match: Match): LinearLayout {
        val card = Ui.card(context)
        val choice = selector(listOf("Преимущество в золоте", "Преимущество в опыте"), "Динамика матча")
        if (!match.goldLead.available && match.xpLead.available) choice.setSelection(1)
        Ui.add(card, choice)
        val details = Ui.column(context)
        Ui.add(card, details)
        fun render() {
            details.removeAllViews()
            val gold = choice.selectedItemPosition != 1
            val trend = if (gold) match.goldLead else match.xpLead
            if (trend.available) {
                val caption = if (trend.fromPlayerTotals) {
                    if (gold) "По сумме заработанного золота игроков"
                    else "По сумме полученного опыта игроков"
                } else "Выше нуля — Radiant, ниже — Dire"
                Ui.add(details, Ui.text(context, caption, 13, Ui.quiet), 3)
                val point = Ui.text(context, observation(trend.points.last()), 14, Ui.lime, true)
                val chart = TrendChart(context, trend.points, choice.selectedItem.toString()) { point.text = observation(it) }
                Ui.add(details, chart, 3)
                Ui.add(details, point, 4)
            } else {
                val field = if (gold) "золоту" else "опыту"
                Ui.add(details, Ui.text(context, "OpenDota не прислала ход матча по " + field + ".", 14, Ui.quiet), 5)
                if (gold) teamTotals(match, Measures.NET_WORTH)?.let { (a, b) ->
                    val lead = a - b
                    Ui.add(details, Ui.text(context, "Итог по нетворсу · " + leadText(lead), 14, Ui.lime, true), 8)
                }
            }
        }
        choice.listen(::render)
        render()
        return card
    }

    private fun observation(point: TrendPoint) = Stats.duration(point.seconds) + " · " + leadText(point.value)
    private fun leadText(value: Int): String = when {
        value > 0 -> "Radiant +" + Ui.number(value)
        value < 0 -> "Dire +" + Ui.number(abs(value.toLong()).coerceAtMost(Int.MAX_VALUE.toLong()).toInt())
        else -> "Равенство"
    }

    private fun team(parent: LinearLayout, label: String, match: Match, radiant: Boolean, open: (Participant) -> Unit) {
        val players = match.participants.filter { it.radiant == radiant }
        if (players.isEmpty()) return
        Ui.add(parent, Ui.text(context, label, 19, teamColor(radiant), true), 7)
        Ui.add(parent, Ui.text(context, "Нажмите на героя, чтобы увидеть его закуп и прокачку", 13, Ui.quiet), 4)
        players.forEach { player ->
            val card = Ui.card(context).apply {
                setOnClickListener { open(player) }
                isFocusable = true
            }
            Ui.add(card, identity(player, compact = true))
            val economy = "Нетворс " + Ui.number(player.stats.netWorth) + " · GPM " + Stats.display(player.gpm)
            val fight = "K/D/A " + Stats.kda(player.kills, player.deaths, player.assists) + " · XPM " + Stats.display(player.xpm)
            Ui.add(card, Ui.text(context, economy, 13, Ui.ink, true), 7)
            Ui.add(card, Ui.text(context, fight, 13, Ui.quiet), 3)
            if (player.equipment.inventory.any { it != null && it > 0 }) {
                Ui.add(card, itemIcons(player.equipment.inventory, 30, interactive = false), 7)
            }
            Ui.add(parent, card, 8)
        }
    }

    fun participant(parent: LinearLayout, match: Match, player: Participant) {
        val hero = book.hero(player.heroId)
        val heroName = hero?.name ?: "Герой #" + player.heroId
        heading(parent, "Карточка участника", "Матч #" + match.id + " · " + if (player.radiant) "Radiant" else "Dire")
        Ui.add(parent, identity(player, compact = false), 12)
        val stats = player.stats
        val level = stats.level?.let { "Уровень " + it } ?: "Уровень неизвестен"
        val headline = Ui.row(context)
        Ui.weight(headline, Ui.card(context).also { Ui.add(it, metric(Ui.number(stats.netWorth), "Нетворс")) })
        Ui.weight(headline, Ui.card(context).also { Ui.add(it, metric(Stats.kda(player.kills, player.deaths, player.assists), level)) }, 8)
        Ui.add(parent, headline, 13)
        val numbers = Ui.card(context)
        val totalKills = if (player.radiant) match.radiantScore else match.direScore
        val killShare = (100.0 * (player.kills.toLong() + player.assists) / totalKills)
            .takeIf { totalKills > 0 && player.kills >= 0 && player.assists >= 0 && it in 0.0..100.0 }
        listOf("Золото в минуту" to Stats.display(player.gpm), "Опыт в минуту" to Stats.display(player.xpm),
            "Урон героям" to Ui.number(stats.heroDamage), "Урон строениям" to Ui.number(stats.towerDamage),
            "Лечение" to Ui.number(stats.healing), "Добивания / денаи" to
                (Stats.display(player.lastHits) + " / " + Ui.number(stats.denies)),
            "Варды / сентри" to (Ui.number(stats.wards) + " / " + Ui.number(stats.sentries)),
            "Участие в убийствах" to Ui.percent(killShare),
            "Участие в драках" to Ui.percent(stats.fightParticipation?.times(100))).forEach { (name, value) ->
            val row = Ui.row(context)
            Ui.weight(row, Ui.text(context, name, 13, Ui.quiet))
            Ui.addRight(row, Ui.text(context, value, 14, Ui.ink, true))
            Ui.add(numbers, row, 4)
        }
        Ui.add(parent, numbers, 10)

        val equipment = player.equipment
        section(parent, "Предметы к концу матча")
        if (equipment.inventory.isEmpty()) {
            Ui.add(parent, Ui.text(context, "Инвентарь недоступен", 14, Ui.quiet), 5)
        } else {
            Ui.add(parent, itemIcons(equipment.inventory, 39), 7)
        }
        if (equipment.backpack.any { it != null && it > 0 }) {
            Ui.add(parent, Ui.text(context, "Рюкзак", 14, Ui.quiet), 8)
            Ui.add(parent, itemIcons(equipment.backpack, 39), 5)
        }
        val neutrals = listOfNotNull(equipment.neutral, equipment.neutralEnhancement).filter { it > 0 }
        if (neutrals.isNotEmpty()) {
            Ui.add(parent, Ui.text(context, "Нейтральный предмет и улучшение", 14, Ui.quiet), 8)
            Ui.add(parent, itemIcons(neutrals, 39), 5)
        }

        val upgrades = player.upgrades.map(book::ability)
        section(parent, "Прокачанные способности")
        if (upgrades.isEmpty()) {
            Ui.add(parent, Ui.text(context, "OpenDota не прислала порядок прокачки для этого игрока.", 14, Ui.quiet), 5)
        } else {
            upgrades.filterNot { it.talent }.groupBy { it.id }.values.forEach { ability ->
                val info = ability.first()
                val row = Ui.row(context)
                row.addView(abilityIcon(info, 33))
                Ui.weight(row, Ui.text(context, info.name, 14, Ui.ink), 8)
                Ui.addRight(row, Ui.text(context, "×" + ability.size, 14, Ui.lime, true))
                Ui.add(parent, row, 6)
            }
            Ui.add(parent, Ui.text(context, "Порядок вложения очков", 14, Ui.quiet), 10)
            val selectedUpgrade = Ui.text(context, "", 13, Ui.quiet, true).apply { visibility = View.GONE }
            upgrades.chunked(7).forEachIndexed { index, group ->
                val row = Ui.row(context)
                group.forEachIndexed { offset, ability ->
                    val step = index * 7 + offset + 1
                    val label = step.toString() + ". " + ability.name
                    val tile = Ui.column(context).apply {
                        gravity = Gravity.CENTER_HORIZONTAL
                        contentDescription = label
                        tooltipText = label
                        isFocusable = true
                        setOnClickListener {
                            selectedUpgrade.text = label
                            selectedUpgrade.visibility = View.VISIBLE
                        }
                    }
                    tile.addView(abilityIcon(ability, 28))
                    tile.addView(Ui.text(context, step.toString(), 10, Ui.quiet))
                    Ui.weight(row, tile)
                }
                repeat(7 - group.size) { Ui.weight(row, View(context)) }
                Ui.add(parent, row, 5)
            }
            Ui.add(parent, selectedUpgrade, 5)
        }
        talentTree(parent, heroName, player.heroId, upgrades)
    }

    private fun talentTree(parent: LinearLayout, hero: String, heroId: Int, upgrades: List<AbilityInfo>) {
        section(parent, "Древо талантов")
        val branches = book.talentTree(heroId)
        val chosen = upgrades.filter { it.talent }.distinctBy { it.id }
        val recorded = chosen.map { it.id }.toSet()
        Ui.add(parent, Ui.text(context, if (upgrades.isEmpty()) "Справочник героя. Выбор в матче неизвестен."
            else "Таланты " + hero + " · выбранные в матче выделены", 13, Ui.quiet), 5)
        branches.forEach { tier ->
            val row = Ui.row(context).apply { gravity = Gravity.TOP }
            val left = tier.options.getOrNull(0)
            val right = tier.options.getOrNull(1)
            Ui.weight(row, talent(left, left?.id in recorded))
            row.addView(Ui.text(context, tier.level.toString(), 13, Ui.quiet, true).apply {
                gravity = Gravity.CENTER
            }, LinearLayout.LayoutParams(Ui.dp(context, 34), Ui.dp(context, 55)))
            Ui.weight(row, talent(right, right?.id in recorded))
            Ui.add(parent, row, 7)
        }
        if (branches.isEmpty()) Ui.add(parent, Ui.text(context, "Ветки героя недоступны", 14, Ui.quiet), 6)
        val current = branches.flatMap { it.options }.map { it.id }.toSet()
        val historical = chosen.filter { it.id !in current }
        if (historical.isNotEmpty()) {
            Ui.add(parent, Ui.text(context, "Другие таланты из записи матча", 14, Ui.quiet), 10)
            historical.forEach { Ui.add(parent, talent(it, true), 5) }
        }
    }

    private fun talent(ability: AbilityInfo?, chosen: Boolean): LinearLayout = Ui.row(context).apply {
        background = Ui.panel(context, Ui.sheet, 10, if (chosen) Ui.lime else Ui.stroke)
        Ui.padding(this, 7, 8)
        if (ability != null) addView(abilityIcon(ability, 21))
        Ui.weight(this, Ui.text(context, ability?.name ?: "—", 11, if (chosen) Ui.lime else Ui.quiet, chosen), 5)
        if (chosen) contentDescription = "Выбранный талант · " + ability?.name
    }

    private fun comparison(parent: LinearLayout, match: Match) {
        section(parent, "Сравнение команд и героев")
        val visible = Measures.entries.filter { measure -> match.participants.any { measure.value(it) != null } }
        if (visible.isEmpty()) {
            Ui.add(parent, Ui.text(context, "Для сравнения нет данных.", 14, Ui.quiet), 6)
            return
        }
        val card = Ui.card(context)
        val choice = selector(visible.map { it.label }, "Показатель для сравнения")
        Ui.add(card, choice)
        val values = Ui.column(context)
        Ui.add(card, values)
        fun render() {
            values.removeAllViews()
            val measure = visible[choice.selectedItemPosition.coerceIn(0, visible.lastIndex)]
            if (measure.canSum) {
                val totals = teamTotals(match, measure)
                if (totals != null) {
                    val (radiant, dire) = totals
                    Ui.add(values, Ui.text(context, "По командам", 15, Ui.ink, true), 6)
                    val scale = maxOf(1, radiant, dire).toDouble()
                    labeledBar(values, "Radiant", radiant, scale, Ui.aqua)
                    labeledBar(values, "Dire", dire, scale, Ui.coral)
                }
            }
            val players = match.participants.mapNotNull { p -> measure.value(p)?.let { p to it } }
                .sortedByDescending { it.second }
            val scale = players.maxOf { it.second }.coerceAtLeast(1).toDouble()
            Ui.add(values, Ui.text(context, "По героям", 15, Ui.ink, true), 11)
            players.forEach { (p, value) ->
                labeledBar(values, book.hero(p.heroId)?.name ?: "Герой #" + p.heroId, value, scale, teamColor(p.radiant))
            }
        }
        choice.listen(::render)
        render()
        Ui.add(parent, card, 8)
    }

    private fun labeledBar(parent: LinearLayout, label: String, value: Int, scale: Double, color: Int) {
        val row = Ui.row(context)
        Ui.weight(row, Ui.text(context, label, 13, color))
        Ui.addRight(row, Ui.text(context, Ui.number(value), 13, Ui.ink, true))
        Ui.add(parent, row, 7)
        Ui.add(parent, HorizontalBar(context, value / scale, color), 2)
    }

    private fun teamTotals(match: Match, measure: Measures): Pair<Int, Int>? {
        fun total(isRadiant: Boolean): Int? {
            val team = match.participants.filter { it.radiant == isRadiant }
            val numbers = team.mapNotNull(measure.value)
            return numbers.sum().takeIf { numbers.isNotEmpty() && team.size == numbers.size }
        }
        val radiant = total(true) ?: return null
        val dire = total(false) ?: return null
        return radiant to dire
    }

    private fun identity(player: Participant, compact: Boolean): LinearLayout {
        val row = Ui.row(context)
        val hero = book.hero(player.heroId)
        val heroName = hero?.name ?: "Герой #" + player.heroId
        row.addView(Ui.portrait(context, artwork, hero?.icon.orEmpty(), heroName, if (compact) 40 else 56).first)
        val labels = Ui.column(context)
        Ui.add(labels, Ui.text(context, heroName, if (compact) 17 else 24, Ui.ink, true))
        Ui.add(labels, Ui.text(context, player.name.ifBlank { "Анонимный игрок" }, 13, Ui.quiet))
        Ui.weight(row, labels, 9)
        if (player.avatar.isNotBlank() || player.accountId > 0) {
            val (frame, image) = Ui.portrait(context, artwork, player.avatar, player.name, 29)
            row.addView(frame)
            if (player.avatar.isBlank()) resolveAvatar(image, player.accountId)
        }
        return row
    }

    private fun itemIcons(ids: List<Int?>, size: Int, interactive: Boolean = true): LinearLayout {
        val row = Ui.row(context)
        val name = Ui.text(context, "", 13, Ui.quiet, true).apply { visibility = View.GONE }
        ids.forEach { id ->
            val item = id?.takeIf { it > 0 }?.let(book::item)
            val label = item?.name ?: if (id == 0) "Пустой слот" else "Нет данных"
            val icon = Ui.portrait(context, artwork, item?.icon.orEmpty(), item?.name ?: "·", size).first
            val cell = Ui.column(context).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                if (interactive) {
                    contentDescription = label
                    tooltipText = label
                    isFocusable = true
                    setOnClickListener {
                        name.text = label
                        name.visibility = View.VISIBLE
                    }
                } else {
                    importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
                }
            }
            cell.addView(icon)
            Ui.weight(row, cell)
        }
        repeat(6 - ids.size) { Ui.weight(row, View(context)) }
        if (!interactive) return row
        return Ui.column(context).apply {
            Ui.add(this, row)
            Ui.add(this, name, 5)
        }
    }

    private fun abilityIcon(ability: AbilityInfo, size: Int): FrameLayout {
        val source = ability.icon
        if (!ability.talent || source.isNotBlank()) {
            return Ui.portrait(context, artwork, source, ability.name, size,
                "/apps/dota2/images/dota_react/icons/innate_icon.png").first
        }
        val frame = Ui.portrait(context, artwork, "", "", size).first
        frame.addView(ImageView(context).apply {
            setImageResource(R.drawable.ic_grind_talent)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            Ui.padding(this, 3, 3)
        }, FrameLayout.LayoutParams(-1, -1))
        return frame
    }

    private fun selector(values: List<String>, accessibleName: String) = Spinner(context).apply {
        val choices = ArrayAdapter(context, android.R.layout.simple_spinner_item, values)
        choices.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        adapter = choices
        minimumHeight = Ui.dp(context, 48)
        contentDescription = accessibleName
    }

    private fun Spinner.listen(render: () -> Unit) {
        onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(p: AdapterView<*>?, v: View?, position: Int, id: Long) = render()
            override fun onNothingSelected(p: AdapterView<*>?) = Unit
        }
    }

    private fun jump(parent: LinearLayout, section: View) {
        (parent.parent as? ScrollView)?.smoothScrollTo(0, section.top)
    }

    private fun heading(parent: LinearLayout, label: String, detail: String) {
        Ui.add(parent, Ui.text(context, label, 30, Ui.ink, true))
        Ui.add(parent, Ui.text(context, detail, 14, Ui.quiet), 4)
    }

    private fun section(parent: LinearLayout, label: String) =
        Ui.add(parent, Ui.text(context, label, 19, Ui.ink, true), 16)

    private fun metric(value: String, label: String, color: Int = Ui.lime) = Ui.column(context).also {
        Ui.add(it, Ui.text(context, value, 25, color, true))
        Ui.add(it, Ui.text(context, label, 13, Ui.quiet), 2)
    }

    private fun teamTitle(side: String, name: String) =
        "Состав " + if (side == name) side else side + " · " + name

    private fun teamColor(radiant: Boolean) = if (radiant) Ui.aqua else Ui.coral
    private fun bookmarkText(saved: Boolean) = if (saved) "Удалить из избранного" else "Сохранить офлайн"

    private enum class Measures(val label: String, val canSum: Boolean, val value: (Participant) -> Int?) {
        NET_WORTH("Нетворс", true, { it.stats.netWorth }),
        HERO_DAMAGE("Урон героям", true, { it.stats.heroDamage }),
        TOWER_DAMAGE("Урон строениям", true, { it.stats.towerDamage }),
        HEALING("Лечение", true, { it.stats.healing }),
        GPM("Золото в минуту", false, { it.gpm.takeIf { value -> value >= 0 } }),
        XPM("Опыт в минуту", false, { it.xpm.takeIf { value -> value >= 0 } }),
        LAST_HITS("Добивания", true, { it.lastHits.takeIf { value -> value >= 0 } }),
        DENIES("Денаи", true, { it.stats.denies }),
    }
}
