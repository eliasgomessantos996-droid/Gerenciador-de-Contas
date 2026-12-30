package com.gerenciadordecontas

import android.content.BroadcastReceiver
import androidx.core.content.FileProvider
import com.gerenciadordecontas.data.StockPage
import com.gerenciadordecontas.data.ValuesPage
import com.gerenciadordecontas.domain.Seen
import com.gerenciadordecontas.domain.Shop
import java.io.IOException
import java.time.Instant
import java.util.Locale
import org.junit.Assert.assertTrue
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowAlarmManager
import org.robolectric.shadows.ShadowLooper
import org.robolectric.util.ReflectionHelpers

/** The app without the internet. A test that wants something from the site says so in [stockPage] or in [valuesPage]. */
class TestApp : App() {

    @Volatile
    var stockPage: () -> String = { throw IOException("no internet in the tests") }

    @Volatile
    var valuesPage: () -> String = { throw IOException("no internet in the tests") }

    override fun download(address: String): String = when (address) {
        StockPage.ADDRESS -> stockPage()
        ValuesPage.ADDRESS -> valuesPage()
        else -> error("nothing to do in $address")
    }

    /** What a phone does by itself. */
    override fun onCreate() {
        // Before Android 13 it takes this to register the receivers of the app.
        shadowOf(this).grantPermissions("$packageName.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION")
        // It would remember the folders of the test before.
        ReflectionHelpers.getStaticField<MutableMap<String, *>>(FileProvider::class.java, "sCache").clear()
        super.onCreate()
    }
}

/** The alarms for the receiver [T], among all the ones of the app. */
inline fun <reified T : BroadcastReceiver> ShadowAlarmManager.alarmsOf(): List<ShadowAlarmManager.ScheduledAlarm> =
    scheduledAlarms.filter { shadowOf(it.operation).savedIntent.component?.className == T::class.java.name }

/** The receivers answer in the background, and what they post to the main thread only runs when a test lets it. */
fun waitFor(what: String, condition: () -> Boolean) {
    val limit = System.nanoTime() + 10_000_000_000
    while (!condition() && System.nanoTime() < limit) {
        ShadowLooper.idleMainLooper()
        Thread.sleep(10)
    }
    assertTrue(what, condition())
}

/** What a shop has in a [stockPage], by the names of the fruits, and when it changed. */
data class Board(val changedAt: Long, val fruits: List<String>, val previous: List<String> = emptyList())

/** What a [stockPage] has counted about a fruit. It is on sale right now when there is no [until]. */
data class Tally(val until: Long?, val normal: Int, val mirage: Int)

/** The address of a fruit in the site. */
private fun addressOf(name: String) = "/values/" + name.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-')

/** A page with the same structure as the one of the site, with less around it. The fruits go by their names. */
fun stockPage(
    shops: Map<Shop, Board>,
    counts: Map<String, Tally> = mapOf("Venom" to Tally(Instant.parse("2026-10-31T14:00:11.431Z").toEpochMilli(), normal = 17, mirage = 80)),
): String = buildString {
    append("<!doctype html><html lang=\"en\"><body><nav><a href=\"/values/kitsune\">Values</a></nav><main>")
    for ((shop, board) in shops) {
        val id = if (shop == Shop.NORMAL) "board-normal" else "board-mirage"
        append(
            """
            <section class="board" aria-labelledby="$id">
              <header class="board-head">
                <div><h2 id="$id">Stock</h2><p class="muted">Changes every ${shop.cycleMs / 3_600_000} hours</p></div>
                <div class="clock"><span class="clock-num" data-countdown="${Instant.ofEpochMilli(board.changedAt + shop.cycleMs)}">--:--:--</span></div>
              </header>
              <div class="tiles">
            """.trimIndent(),
        )
        for (name in board.fruits) {
            append(
                """

                <a class="tile" href="${addressOf(name)}" style="--rc:#b4b4b4">
                  <span class="tile-img"><img src="https://vulcanvalues.com/img/items/x.webp" alt="" loading="lazy" width="72" height="72"></span>
                  <span class="tile-name">$name</span>
                  <span class="tile-rar">Common</span>
                  <span class="tile-price">${'$'}30,000</span>
                  <span class="tile-price tile-robux">R${'$'} 100</span>
                </a>
                """.trimIndent(),
            )
        }
        append(
            """

              </div>
              <p class="prev"><span class="prev-label">Previous stock</span> ${board.previous.joinToString()}</p>
              <p class="muted small">Changed <time data-ago="${Instant.ofEpochMilli(board.changedAt)}">1 hour ago</time>. The timer starts when the site detects the new stock.</p>
            </section>
            """.trimIndent(),
        )
    }
    append(
        """

        <section class="lastseen seen-box" aria-labelledby="ls-title">
          <h2 id="ls-title">Last Seen</h2>
          <p class="muted">Fruits in stock now come first, then the most recently seen. Counts are since tracking began.</p>
          <ul class="seen-grid">
        """.trimIndent(),
    )
    for ((name, count) in counts) {
        val (total, normal, mirage) = listOf(count.normal + count.mirage, count.normal, count.mirage).map { "%,d".format(Locale.US, it) }
        val time = count.until?.let(Instant::ofEpochMilli)
        append(
            """

            <li>
              <a class="seen-card${if (time == null) " is-now" else ""}" href="${addressOf(name)}">
                <span class="tile-img"><img src="https://vulcanvalues.com/img/items/x.webp" alt="" loading="lazy" width="44" height="44"></span>
                <span class="seen-main">
                  <span class="seen-name">$name</span>
                  <span class="seen-when">
                    ${if (time == null) "<span class=\"badge-on\">In mirage stock now</span>" else "Last seen <time data-ago=\"$time\" datetime=\"$time\">3 days ago</time>"}
                  </span>
                </span>
                <span class="seen-stats">
                  <span><strong>$total</strong><small>Times seen</small></span>
                  <span><strong>$normal</strong><small>Normal</small></span>
                  <span><strong>$mirage</strong><small>Mirage</small></span>
                </span>
              </a>
            </li>
            """.trimIndent(),
        )
    }
    append("</ul></section></main></body></html>")
}

/** What a [valuesPage] says of one thing. The [trend] is in the words of the site. */
data class Price(val value: Long?, val demand: Int? = 5, val trend: String? = "stable")

/** The addresses of the site: the fruits, the game passes and some of the rest, with a skin that the app does not have. */
private val fruitAddresses = (
    "dragon-west dragon-east kitsune control magnet yeti gas tiger lightning venom dough pain t-rex gravity mammoth spirit shadow " +
        "portal buddha blizzard creation phoenix sound spider love magma quake diamond light ghost eagle rubber ice sand dark flame " +
        "spike smoke bomb spring blade spin rocket"
    ).split(" ")
private val passAddresses =
    "fruit-notifier dark-blade mythical-scrolls legendary-scrolls 1-fruit-storage 2x-mastery 2x-money 2x-boss-drops fast-boats".split(" ")
private val limitedAddresses = "hellfire-gas galaxy-empyrean-kitsune fiend-yeti empyrean-kitsune werewolf-tiger".split(" ")

/**
 * A page with the same structure as the one of the site, with less around it. What is not in [prices] nor in [permanent],
 * by address, is worth 1 million and, permanent, 100 million.
 */
fun valuesPage(prices: Map<String, Price> = emptyMap(), permanent: Map<String, Price> = emptyMap()): String = buildString {
    append("<!doctype html><html lang=\"en\"><body><nav><a class=\"nav\" href=\"/values/kitsune\">Kitsune</a></nav><main><div class=\"vgrid\">")
    for (address in fruitAddresses + passAddresses + limitedAddresses) {
        val price = prices[address] ?: Price(1_000_000)
        val perm = if (address in fruitAddresses) permanent[address] ?: Price(100_000_000) else null
        append(
            """

            <a class="vcard${if (perm == null) "" else " has-perm"}" href="/values/$address" style="--rc:#ff3b3b"
               data-name="${address.replace('-', ' ')}" data-rar="mythical"
               data-val="${price.value ?: ""}" data-dem="${price.demand ?: ""}"
               ${if (perm == null) "" else "data-pval=\"${perm.value ?: ""}\" data-pdem=\"${perm.demand ?: ""}\""}
               data-beli="6000000" data-pos="9">
              <span class="tile-img vc-stage"><img src="https://vulcanvalues.com/img/items/x.webp" alt="$address" loading="lazy" width="256" height="256"></span>
              <span class="vc-body">
                <span class="tile-name" title="$address">$address</span>
                <span class="vc-meta">
                  <span class="vc-tier"><span>Mythical</span></span>
                  <span class="dem vc-dem vc-phys vc-dem-mid" role="img" title="Demand ${price.demand} of 10, Average"><span class="num">${price.demand}<i>/10</i></span></span>
            """.trimIndent(),
        )
        for ((view, trend) in listOf("phys" to price.trend, "perm" to perm?.trend)) {
            if (trend == null) continue
            val hidden = if (view == "perm") " hidden" else ""
            append("\n<span class=\"trend trend-$trend vc-trend vc-$view\"$hidden title=\"Value trend: $trend\"><svg viewBox=\"0 0 24 24\"><path d=\"M12 3Z\"/></svg></span>")
        }
        append("\n</span><span class=\"vcard-val vc-val vc-phys\" title=\"Value\"><span class=\"vnum num-display\">1M</span></span></span></a>")
    }
    append("</div></main></body></html>")
}
