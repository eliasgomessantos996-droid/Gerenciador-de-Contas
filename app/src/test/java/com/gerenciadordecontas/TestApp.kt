package com.gerenciadordecontas

import com.gerenciadordecontas.data.StockPage
import com.gerenciadordecontas.data.ValuesPage
import com.gerenciadordecontas.domain.Shop
import java.io.IOException
import java.time.Instant
import org.robolectric.Shadows.shadowOf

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

    /** Before Android 13 the tests need it to register the receivers of the app. A phone gives it when it installs the app. */
    override fun onCreate() {
        shadowOf(this).grantPermissions("$packageName.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION")
        super.onCreate()
    }
}

/** What a shop has in a [stockPage], by the names of the fruits, and when it changed. */
data class Board(val changedAt: Long, val fruits: List<String>, val previous: List<String> = emptyList())

/** A page with the same structure as the one of the site, with less around it. */
fun stockPage(shops: Map<Shop, Board>): String = buildString {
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

                <a class="tile" href="/values/${name.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-')}" style="--rc:#b4b4b4">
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
    append("<section class=\"seen\"><h2>Last seen</h2><a class=\"tile\" href=\"/values/dragon-east\"><span class=\"tile-name\">Dragon (East)</span></a>")
    append("<time data-ago=\"2026-12-01T00:00:00.000Z\">weeks ago</time></section></main></body></html>")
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
