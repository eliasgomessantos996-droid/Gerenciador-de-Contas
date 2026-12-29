package com.gerenciadordecontas.data

import com.gerenciadordecontas.domain.Demand
import com.gerenciadordecontas.domain.Fruit
import com.gerenciadordecontas.domain.ListedValue
import com.gerenciadordecontas.domain.Tradable
import com.gerenciadordecontas.domain.TradeValue
import com.gerenciadordecontas.domain.Trend
import com.gerenciadordecontas.domain.ValueTable

/** The page of [VulcanSite] that shows what everything is worth among players. The site renews it every half hour. */
object ValuesPage {

    const val ADDRESS = VulcanSite.ADDRESS + "/values"

    /** The page has them all. With so many missing it is no longer what it was, and no table is better than a wrong one. */
    private const val MIN_FRUITS = 30

    /** Finds the values in the [html], or null when it no longer looks the way it did. */
    fun parse(html: String, readAt: Long): ValueTable? {
        val normal = mutableMapOf<String, ListedValue>()
        val permanent = mutableMapOf<String, ListedValue>()
        var fruits = 0
        for (match in card.findAll(html)) {
            val (head, body) = match.destructured
            val data = attribute.findAll(head).associate { it.groupValues[1] to it.groupValues[2] }
            val item = find(data["href"].orEmpty().substringAfterLast('/')) ?: continue
            val trends = trend.findAll(body).associate { it.groupValues[2] to trends[it.groupValues[1]] }
            read(data["data-val"], data["data-dem"], trends["phys"])?.let {
                normal[item.id] = it
                if (item is Fruit) fruits++
            }
            if (item.hasPermanent) read(data["data-pval"], data["data-pdem"], trends["perm"])?.let { permanent[item.id] = it }
        }
        return if (fruits < MIN_FRUITS) null else ValueTable(normal, permanent, readAt)
    }

    private val card = Regex("""<a class="vcard\b([^>]*)>(.*?)</a>""", RegexOption.DOT_MATCHES_ALL)
    private val attribute = Regex("""([a-z-]+)="([^"]*)"""")
    private val trend = Regex("""class="trend trend-([a-z-]+) [^"]*\bvc-(phys|perm)"""")

    private fun read(value: String?, demand: String?, trend: Trend?): ListedValue? {
        val number = value?.toLongOrNull()?.takeIf { it in 1..TradeValue.MAX } ?: return null
        return ListedValue(number, trend, demand?.toIntOrNull()?.let(::demandOf), ListedValue.Source.VULCAN)
    }

    /** From 1 to 10, divided the way the site itself explains it. */
    private fun demandOf(grade: Int): Demand? = when (grade) {
        in 1..4 -> Demand.LOW
        in 5..7 -> Demand.MEDIUM
        in 8..10 -> Demand.HIGH
        else -> null
    }

    /** The words of the site. The other one, "stable", says nothing new. */
    private val trends = mapOf(
        "overpaid" to Trend.OVERPAID,
        "underpaid" to Trend.UNDERPAID,
        "rising" to Trend.RISING,
        "doing-well" to Trend.RISING,
        "recovering" to Trend.RISING,
        "declining" to Trend.FALLING,
        "lowering" to Trend.FALLING,
        "fluctuating" to Trend.UNSTABLE,
        "unstable" to Trend.UNSTABLE,
    )

    /** The page writes the names in its addresses the way the app writes the ids of the fruits, but with hyphens. */
    private fun find(address: String): Tradable? = Tradable.find(others[address] ?: address.replace('-', '_'))

    /** What the app calls something else. */
    private val others = mapOf(
        "werewolf-tiger" to "werewolf",
        "hellfire-gas" to "hellfire",
        "fiend-yeti" to "fiend",
        "empyrean-kitsune" to "empyrean",
        "fruit-notifier" to "pass_fruit_notifier",
        "mythical-scrolls" to "pass_mythical_scrolls",
        "dark-blade" to "pass_dark_blade",
        "legendary-scrolls" to "pass_legendary_scrolls",
        "2x-money" to "pass_double_money",
        "2x-mastery" to "pass_double_mastery",
        "1-fruit-storage" to "pass_fruit_storage",
        "fast-boats" to "pass_fast_boats",
        "2x-boss-drops" to "pass_double_drops",
    )
}
