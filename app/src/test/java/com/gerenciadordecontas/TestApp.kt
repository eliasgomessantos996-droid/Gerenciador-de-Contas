package com.gerenciadordecontas

import com.gerenciadordecontas.domain.Shop
import java.io.IOException
import java.time.Instant
import org.robolectric.Shadows.shadowOf

/** The app without the internet. A test that wants something in the shops says so in [stockPage]. */
class TestApp : App() {

    @Volatile
    var stockPage: () -> String = { throw IOException("no internet in the tests") }

    override fun downloadStock(): String = stockPage()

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
