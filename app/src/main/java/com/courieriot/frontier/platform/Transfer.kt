package com.courieriot.frontier.platform

import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.common.BitMatrix
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import kotlin.random.Random

/**
 * Phone-to-phone save transfer over the local Wi-Fi network. No servers or accounts:
 * the sending phone listens on a random port and shows a code (and QR code) with its
 * address and a 4-digit PIN; the receiving phone connects directly and pulls the save.
 */
object Transfer {
    const val PREFIX = "frontier://"

    fun localIp(): String? = runCatching {
        NetworkInterface.getNetworkInterfaces().toList()
            .filter { it.isUp && !it.isLoopback }
            .flatMap { it.inetAddresses.toList() }
            .filterIsInstance<Inet4Address>()
            .firstOrNull { it.isSiteLocalAddress }
            ?.hostAddress
    }.getOrNull()

    class Sender(private val payload: String) {
        val pin = Random.nextInt(1000, 10000).toString()
        private val server = ServerSocket(0)
        val port = server.localPort
        val ip = localIp()
        val code: String? get() = ip?.let { "$it:$port:$pin" }

        /** Waits for one receiver (up to 3 minutes). Returns true when the save was sent. */
        suspend fun serve(): Boolean = withContext(Dispatchers.IO) {
            try {
                server.soTimeout = 180_000
                while (true) {
                    val s = server.accept()
                    s.use { sock ->
                        sock.soTimeout = 15_000
                        val r = BufferedReader(InputStreamReader(sock.getInputStream()))
                        val hello = r.readLine() ?: ""
                        val out = sock.getOutputStream()
                        if (hello.trim() == "FRONTIER $pin") {
                            val bytes = payload.toByteArray()
                            out.write("OK ${bytes.size}\n".toByteArray())
                            out.write(bytes)
                            out.flush()
                            return@withContext true
                        } else {
                            out.write("NO\n".toByteArray())
                            out.flush()
                        }
                    }
                }
                @Suppress("UNREACHABLE_CODE")
                false
            } catch (e: Exception) {
                false
            } finally {
                runCatching { server.close() }
            }
        }

        fun close() {
            runCatching { server.close() }
        }
    }

    /** Parses "ip:port:pin" (optionally with the frontier:// prefix). */
    fun parse(code: String): Triple<String, Int, String>? {
        val c = code.trim().removePrefix(PREFIX)
        val parts = c.split(":")
        if (parts.size != 3) return null
        val port = parts[1].toIntOrNull() ?: return null
        return Triple(parts[0], port, parts[2])
    }

    /** Connects to a sender and returns the save text, or an error message prefixed with "!". */
    suspend fun receive(code: String): String = withContext(Dispatchers.IO) {
        val (ip, port, pin) = parse(code) ?: return@withContext "!That code doesn't look right."
        try {
            Socket().use { s ->
                s.connect(InetSocketAddress(ip, port), 6000)
                s.soTimeout = 15_000
                s.getOutputStream().apply { write("FRONTIER $pin\n".toByteArray()); flush() }
                val input = s.getInputStream()
                // read the header line byte by byte so the payload isn't buffered away
                val header = StringBuilder()
                while (true) {
                    val b = input.read()
                    if (b < 0 || b == '\n'.code) break
                    header.append(b.toChar())
                }
                val h = header.toString()
                if (!h.startsWith("OK ")) return@withContext "!The other phone rejected the PIN."
                val len = h.removePrefix("OK ").trim().toInt()
                val data = ByteArray(len)
                var got = 0
                while (got < len) {
                    val n = input.read(data, got, len - got)
                    if (n < 0) break
                    got += n
                }
                if (got < len) return@withContext "!Transfer was cut off."
                String(data, Charsets.UTF_8)
            }
        } catch (e: Exception) {
            "!Couldn't reach the other phone. Are both on the same Wi-Fi?"
        }
    }

    fun qr(text: String, size: Int = 41): BitMatrix? = runCatching {
        QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, size, size, mapOf(EncodeHintType.MARGIN to 1))
    }.getOrNull()
}
