package pl.emoaitab.app

import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.security.SecureRandom
import org.json.JSONObject

/** Short-lived loopback receiver, reached from Windows through an authorized ADB USB tunnel. */
class UsbKeyReceiver(private val save: (String) -> Unit, private val done: () -> Unit) : AutoCloseable {
    val code = (SecureRandom().nextInt(900000) + 100000).toString()
    private val server = ServerSocket(18765, 1, InetAddress.getByName("127.0.0.1"))
    @Volatile private var closed = false
    @Volatile private var client: Socket? = null
    fun start() {
        Thread {
            val expires = System.currentTimeMillis() + 300000
            var attempts = 0
            try {
                while (!closed && attempts < 5 && System.currentTimeMillis() < expires) {
                    server.soTimeout = (expires - System.currentTimeMillis()).coerceIn(1, 300000).toInt()
                    server.accept().use { socket ->
                        client = socket
                        socket.soTimeout = 5000
                        attempts++
                        var accepted = false
                        val reply = runCatching {
                            val input = socket.getInputStream()
                            val bytes = java.io.ByteArrayOutputStream()
                            val requestExpires = minOf(expires, System.currentTimeMillis() + 5000)
                            while (true) {
                                val remaining = requestExpires - System.currentTimeMillis()
                                require(remaining > 0 && !closed)
                                socket.soTimeout = remaining.toInt()
                                val b = input.read()
                                if (b < 0 || b == 10) break
                                require(bytes.size() < 4096)
                                bytes.write(b)
                            }
                            val payload = JSONObject(bytes.toString("UTF-8"))
                            require(payload.optString("code") == code)
                            check(!closed && System.currentTimeMillis() < expires)
                            save(payload.getString("apiKey"))
                            accepted = true
                            "OK"
                        }.getOrDefault("ERROR")
                        socket.getOutputStream().write((reply + "\n").toByteArray())
                        socket.getOutputStream().flush()
                        if (accepted) { done(); close() }
                    }
                    client = null
                }
            } catch (_: Exception) { /* No request content or key is logged. */ }
            finally { close() }
        }.apply { name = "iskra-usb-config"; isDaemon = true; start() }
    }
    override fun close() {
        closed = true
        runCatching { client?.close() }
        runCatching { server.close() }
    }
}
