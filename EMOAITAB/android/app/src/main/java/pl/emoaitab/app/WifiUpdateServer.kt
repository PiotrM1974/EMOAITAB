package pl.emoaitab.app

import android.content.Context
import android.content.pm.PackageManager
import java.io.File
import java.io.InputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.security.MessageDigest
import java.security.SecureRandom

class WifiUpdateServer(private val context: Context, address: InetAddress, private val status: (String) -> Unit, private val ready: (String) -> Unit) : AutoCloseable {
    private val listener = ServerSocket(0, 2, address)
    val url = "http://${address.hostAddress}:${listener.localPort}"
    val code = (SecureRandom().nextInt(900000) + 100000).toString()
    private val deadline = System.currentTimeMillis() + 600000
    @Volatile private var closed = false
    @Volatile private var client: Socket? = null
    private var badCodes = 0
    private val directory = File(context.cacheDir, "wifi-update").apply { mkdirs() }

    fun start() {
        synchronized(commitLock) { File(directory, "verified.apk").delete() }
        Thread {
            try {
                while (!closed && System.currentTimeMillis() < deadline && badCodes < 5) {
                    listener.soTimeout = (deadline - System.currentTimeMillis()).coerceIn(1, 600000).toInt()
                    listener.accept().use { socket ->
                        client = socket
                        runCatching { handle(socket) }.onFailure { runCatching { reply(socket, 400, "Żądanie odrzucone lub transfer przerwany.") } }
                        client = null
                    }
                }
            } catch (_: Exception) { /* Session closed or expired. No request bodies logged. */ }
            finally { close(); status("Odbiór Wi-Fi zakończony. Możesz włączyć nową sesję.") }
        }.apply { name = "iskra-wifi-update"; isDaemon = true; start() }
    }
    private fun handle(socket: Socket) {
        socket.soTimeout = 10000
        val input = socket.getInputStream()
        val headerDeadline = minOf(deadline, System.currentTimeMillis() + 10000)
        var headerBytes = 0
        fun line(): String {
            val bytes = java.io.ByteArrayOutputStream()
            while (true) {
                check(System.currentTimeMillis() < headerDeadline)
                socket.soTimeout = (headerDeadline - System.currentTimeMillis()).coerceAtLeast(1).toInt()
                val value = input.read()
                check(value >= 0 && ++headerBytes <= 16384 && bytes.size() < 4096)
                if (value == 10) return bytes.toString("US-ASCII").trimEnd('\r')
                bytes.write(value)
            }
        }
        val request = line().split(' ')
        require(request.size == 3)
        val headers = linkedMapOf<String, String>()
        while (true) {
            val line = line()
            if (line.isEmpty()) break
            require(line.contains(':'))
            val name = line.substringBefore(':').lowercase()
            require(!headers.containsKey(name))
            headers[name] = line.substringAfter(':').trim()
        }
        require(headers["host"] == url.removePrefix("http://"))
        if (request[0] == "GET" && request[1] == "/") { reply(socket, 200, PAGE, "text/html; charset=utf-8"); return }
        if (request[0] != "POST" || request[1] != "/upload") { reply(socket, 404, "Nie znaleziono."); return }
        require(headers["origin"] == url && headers["transfer-encoding"] == null)
        if (headers["x-iskra-code"] != code) {
            badCodes++
            reply(socket, 403, "Nieprawidłowy kod. Sprawdź ekran tabletu.")
            return
        }
        val length = headers["content-length"]?.toLongOrNull() ?: error("Missing length")
        require(length in 1..262144000)
        val temporary = File(directory, "incoming-${java.util.UUID.randomUUID()}.part")
        try {
            status("Odbieram aktualizację przez Wi-Fi…")
            val transferDeadline = minOf(deadline, System.currentTimeMillis() + 150000)
            temporary.outputStream().use { output ->
                val buffer = ByteArray(65536)
                var remaining = length
                while (remaining > 0) {
                    check(!closed && System.currentTimeMillis() < transferDeadline)
                    socket.soTimeout = minOf(10000L, transferDeadline - System.currentTimeMillis()).coerceAtLeast(1).toInt()
                    val count = input.read(buffer, 0, minOf(buffer.size.toLong(), remaining).toInt())
                    check(count > 0)
                    output.write(buffer, 0, count)
                    remaining -= count
                }
            }
            val info = validateApk(context, temporary)
            val target = File(directory, "verified.apk")
            synchronized(commitLock) { check(!closed); check(temporary.renameTo(target)) }
            reply(socket, 200, "APK sprawdzony. Na tablecie kliknij Zainstaluj aktualizację i potwierdź w Androidzie.")
            ready(info)
            closed = true
        } catch (_: Exception) {
            reply(socket, 400, "Plik odrzucony. Wymagany APK EMOAITAB z tym samym podpisem i nie starszą wersją. Sprawdź też połączenie Wi-Fi.")
            status("Aktualizacja odrzucona. Dotychczasowa aplikacja działa bez zmian.")
        } finally { temporary.delete() }
    }
    private fun reply(socket: Socket, code: Int, text: String, type: String = "text/plain; charset=utf-8") {
        val bytes = text.toByteArray(Charsets.UTF_8)
        socket.getOutputStream().apply {
            write(("HTTP/1.1 $code Response\r\nContent-Type: $type\r\nContent-Length: ${bytes.size}\r\nCache-Control: no-store\r\nX-Content-Type-Options: nosniff\r\nX-Frame-Options: DENY\r\nConnection: close\r\n\r\n").toByteArray())
            write(bytes); flush()
        }
    }
    override fun close() { synchronized(commitLock) { closed = true }; runCatching { client?.close() }; runCatching { listener.close() } }

    companion object {
        private val commitLock = Any()
        @Suppress("DEPRECATION")
        fun validateApk(context: Context, apk: File): String {
            val flags = PackageManager.GET_SIGNING_CERTIFICATES
            val candidate = context.packageManager.getPackageArchiveInfo(apk.absolutePath, flags) ?: error("Invalid APK")
            val installed = context.packageManager.getPackageInfo(context.packageName, flags)
            require(candidate.packageName == context.packageName && candidate.longVersionCode >= installed.longVersionCode)
            fun signers(info: android.content.pm.PackageInfo) = info.signingInfo?.apkContentsSigners?.map { android.util.Base64.encodeToString(it.toByteArray(), android.util.Base64.NO_WRAP) }?.toSet().orEmpty()
            val expected = signers(installed)
            require(expected.isNotEmpty() && signers(candidate) == expected)
            val digest = MessageDigest.getInstance("SHA-256")
            apk.inputStream().use { input -> val buffer = ByteArray(65536); while (true) { val count = input.read(buffer); if (count < 0) break; digest.update(buffer, 0, count) } }
            val hash = digest.digest().joinToString("") { "%02x".format(it) }
            return "Wersja ${candidate.versionName} (${candidate.longVersionCode})\nPodpis zgodny. SHA-256:\n$hash"
        }
        private val PAGE = """<!doctype html><html lang="pl"><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>Aktualizacja ISKRY</title>
<style>body{background:#101820;color:#eef8ff;font:18px system-ui;max-width:620px;margin:50px auto;padding:24px}input,button{display:block;font:inherit;margin:18px 0;padding:14px;max-width:100%;box-sizing:border-box}button{background:#42dbe2;border:0;border-radius:12px}progress{width:100%}#status{white-space:pre-wrap}</style>
<h1>Aktualizacja ISKRY</h1><p>Wpisz kod z tabletu i wybierz nowy APK EMOAITAB. Instalację potwierdzisz na tablecie.</p>
<label>Kod z tabletu<input id="code" inputmode="numeric" maxlength="6" autocomplete="off"></label><label>Plik aplikacji APK<input id="apk" type="file" accept=".apk"></label><button id="send">Prześlij aktualizację</button><progress id="progress" max="100" value="0"></progress><p id="status" role="status"></p>
<script>const button=document.getElementById('send'),status=document.getElementById('status');button.onclick=()=>{const file=document.getElementById('apk').files[0],code=document.getElementById('code').value.trim();if(!file||!/^\d{6}$/.test(code)){status.textContent='Wybierz APK i wpisz sześciocyfrowy kod.';return}if(file.size>262144000){status.textContent='Plik jest zbyt duży (maks. 250 MiB).';return}button.disabled=true;const xhr=new XMLHttpRequest();xhr.open('POST','/upload');xhr.setRequestHeader('X-Iskra-Code',code);xhr.setRequestHeader('Content-Type','application/vnd.android.package-archive');xhr.timeout=160000;xhr.upload.onprogress=e=>{if(e.lengthComputable)document.getElementById('progress').value=e.loaded/e.total*100};xhr.onload=()=>{status.textContent=xhr.responseText;button.disabled=false};xhr.onerror=xhr.ontimeout=()=>{status.textContent='Połączenie przerwane. Sprawdź tablet i włącz nową sesję.';button.disabled=false};status.textContent='Wysyłam…';xhr.send(file)};</script></html>"""
    }
}
