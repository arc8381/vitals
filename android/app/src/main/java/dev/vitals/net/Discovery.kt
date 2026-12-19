package dev.vitals.net

import dev.vitals.DiscoveryReply
import dev.vitals.Host
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress

/** UDP broadcast discovery. Returns every Vitals server that answers within [waitMs]. */
object Discovery {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun scan(waitMs: Long = 2000): List<Host> = withContext(Dispatchers.IO) {
        val found = LinkedHashMap<String, Host>()
        runCatching {
            DatagramSocket().use { sock ->
                sock.broadcast = true
                sock.soTimeout = 400
                val msg = "VITALS_DISCOVER".toByteArray()
                sock.send(DatagramPacket(msg, msg.size, InetAddress.getByName("255.255.255.255"), 8766))
                withTimeoutOrNull(waitMs) {
                    val buf = ByteArray(512)
                    while (true) {
                        val p = DatagramPacket(buf, buf.size)
                        try { sock.receive(p) } catch (_: java.net.SocketTimeoutException) { continue }
                        runCatching { json.decodeFromString<DiscoveryReply>(String(p.data, 0, p.length)) }
                            .getOrNull()?.takeIf { it.app == "vitals" }
                            ?.let { found[p.address.hostAddress!!] = Host(it.name, p.address.hostAddress!!, it.port) }
                    }
                }
            }
        }
        found.values.toList()
    }
}
