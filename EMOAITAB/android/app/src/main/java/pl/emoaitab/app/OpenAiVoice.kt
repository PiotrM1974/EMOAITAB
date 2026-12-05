package pl.emoaitab.app

import android.content.Context
import android.media.MediaDataSource
import android.media.MediaPlayer
import android.media.AudioAttributes
import android.os.Handler
import android.os.Looper
import org.json.JSONObject
import java.net.URL
import javax.net.ssl.HttpsURLConnection
import java.util.concurrent.Executors

class OpenAiVoice(private val context: Context) : AutoCloseable {
    private val worker = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private var generation = 0
    private var player: MediaPlayer? = null
    private var source: MediaDataSource? = null
    private val localSpeechCache = linkedMapOf<String, ByteArray>()
    var isBusy = false
        private set

    fun speak(text: String, expression: String = "neutral", onStart: () -> Unit = {}, canPlay: () -> Boolean = { true }, onComplete: () -> Unit = {}, done: () -> Unit) {
        stop()
        isBusy = true
        val request = generation
        worker.execute {
            val result = runCatching { synthesize(text, expression) }
            main.post {
                if (request != generation) { result.getOrNull()?.fill(0); return@post }
                val audio = result.getOrNull()
                if (audio == null) { isBusy = false; done(); return@post }
                val data = object : MediaDataSource() {
                    override fun getSize() = audio.size.toLong()
                    override fun readAt(position: Long, buffer: ByteArray, offset: Int, size: Int): Int {
                        if (position < 0 || position >= audio.size) return -1
                        val count = minOf(size, audio.size - position.toInt())
                        audio.copyInto(buffer, offset, position.toInt(), position.toInt() + count)
                        return count
                    }
                    override fun close() { audio.fill(0) }
                }
                source = data
                runCatching {
                    player = MediaPlayer().apply {
                        setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANT).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
                        setDataSource(data)
                        setOnPreparedListener {
                            if (request == generation) {
                                if (!canPlay()) { stop(); done(); return@setOnPreparedListener }
                                onStart(); it.start()
                                val guard = object : Runnable {
                                    override fun run() {
                                        if (request != generation) return
                                        if (!canPlay()) { stop(); done() } else main.postDelayed(this, 500)
                                    }
                                }
                                main.postDelayed(guard, 500)
                            }
                        }
                        setOnCompletionListener { stop(); onComplete(); done() }
                        setOnErrorListener { _, _, _ -> stop(); done(); true }
                        prepareAsync()
                    }
                }.onFailure { stop(); done() }
            }
        }
    }

    fun synthesize(text: String, expression: String): ByteArray {
        require(text.isNotBlank() && text.length <= 1500)
        val key = SecureOpenAiStore(context).load() ?: error("Missing API key")
        val tone = if (expression in listOf("sad", "annoyed"))
            "Temat jest poważny: mów spokojnie, ciepło i z empatią, bez żartobliwości ani przesady." else
            "Jesteś ISKRĄ: figlarną, sympatyczną domową towarzyszką. Głos lekko kreskówkowy, żywy, z uśmiechem, zabawną intonacją i odrobiną teatralności. Bez piskliwości, krzyku i przesadnego tempa."
        val spoken = PolishSpeechText.normalize(text)
        // Only fixed device acknowledgements, never names, notes or private messages.
        val cacheable = expression == "neutral" && (spoken == "Już jestem." || spoken == LocalCommandPolicy.introduction(true) || spoken == LocalCommandPolicy.introduction(false) || Regex("^(Głośność|Jasność|Poziom baterii): [0-9]{1,3} procent\\.$").matches(spoken))
        if (cacheable) synchronized(localSpeechCache) { localSpeechCache[spoken]?.let { return it.copyOf() } }
        val body = JSONObject().put("model", "gpt-4o-mini-tts").put("voice", "marin").put("speed", 1.12)
            .put("input", spoken).put("response_format", "mp3")
            .put("instructions", "Mów po polsku, z naturalnym polskim akcentem i wyraźną wymową, żwawo bez długich pauz. Temperatury czytaj z poprawną odmianą i słowem Celsjusza. Prędkości czytaj dokładnie jako kilometry na godzinę lub metry na sekundę; nigdy nie zamieniaj na na do. Zachowuj polską odmianę liczb, jednostek i nazw. Nie używaj angielskiej wymowy skrótów. Czytaj dokładnie podany tekst, nic nie dodawaj. $tone")
        val connection = URL("https://api.openai.com/v1/audio/speech").openConnection() as HttpsURLConnection
        try {
            connection.instanceFollowRedirects = false
            connection.connectTimeout = 10000
            connection.readTimeout = 35000
            connection.requestMethod = "POST"
            connection.setRequestProperty("Authorization", "Bearer $key")
            connection.setRequestProperty("Content-Type", "application/json")
            connection.doOutput = true
            connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            check(connection.responseCode in 200..299) { "Speech unavailable" }
            return connection.inputStream.use { input ->
                val output = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    check(output.size() + count <= 8 * 1024 * 1024)
                    output.write(buffer, 0, count)
                }
                output.toByteArray().also { bytes ->
                    check(bytes.isNotEmpty())
                    if (cacheable && bytes.size <= 100000) synchronized(localSpeechCache) {
                        localSpeechCache.put(spoken, bytes.copyOf())?.fill(0)
                        while (localSpeechCache.size > 6) localSpeechCache.remove(localSpeechCache.keys.first())?.fill(0)
                    }
                }
            }
        } finally { connection.disconnect() }
    }
    fun stop() {
        isBusy = false
        generation++
        runCatching { player?.release() }; player = null
        runCatching { source?.close() }; source = null
    }
    override fun close() { stop(); worker.shutdownNow(); synchronized(localSpeechCache) { localSpeechCache.values.forEach { it.fill(0) }; localSpeechCache.clear() } }
}
