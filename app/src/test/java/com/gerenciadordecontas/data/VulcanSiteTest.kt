package com.gerenciadordecontas.data

import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class VulcanSiteTest {

    private val page = "<html><body>" + "Vulcão, ".repeat(40_000) + "</body></html>"

    /** A site of its own, that answers one request with [body] and gives [use] the headers that arrived. */
    private fun <T> withServer(status: String, body: ByteArray, use: (address: String, headers: () -> Map<String, String>) -> T): T =
        ServerSocket(0, 1, InetAddress.getLoopbackAddress()).use { server ->
            val headers = CompletableFuture<Map<String, String>>()
            thread(isDaemon = true) {
                try {
                    server.accept().use { socket ->
                        val lines = socket.getInputStream().bufferedReader().lineSequence().drop(1).takeWhile { it.isNotEmpty() }
                        headers.complete(lines.associate { it.substringBefore(':').lowercase() to it.substringAfter(':').trim() })
                        socket.getOutputStream().run {
                            write("HTTP/1.1 $status\r\nContent-Length: ${body.size}\r\nConnection: close\r\n\r\n".toByteArray())
                            write(body)
                            flush()
                        }
                    }
                } catch (_: IOException) {
                    // The app hung up before the end.
                }
            }
            use("http://127.0.0.1:${server.localPort}/stock") { headers.get(5, TimeUnit.SECONDS) }
        }

    @Test
    fun `downloads the page without saying which phone is asking`() = withServer("200 OK", page.toByteArray()) { address, headers ->
        assertEquals(page, VulcanSite.download(address))
        assertEquals("Mozilla/5.0 (Android)", headers()["user-agent"])
        assertEquals("text/html", headers()["accept"])
        assertEquals(emptySet<String>(), headers().keys - setOf("user-agent", "accept", "host", "connection", "cache-control", "pragma", "accept-encoding"))
    }

    @Test
    fun `an error or a page without end is refused`() {
        withServer("503 Service Unavailable", page.toByteArray()) { address, _ -> assertThrows(IOException::class.java) { VulcanSite.download(address) } }
        withServer("200 OK", ByteArray(1_500_000)) { address, _ -> assertThrows(IOException::class.java) { VulcanSite.download(address) } }
        assertThrows(IOException::class.java) { VulcanSite.download("http://127.0.0.1:1/stock") }
    }
}
