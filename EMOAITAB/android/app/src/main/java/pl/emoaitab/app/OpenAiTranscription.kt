package pl.emoaitab.app

import android.content.Context
import org.json.JSONObject
import java.net.URL
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.net.ssl.HttpsURLConnection

/** Only explicitly gated command audio is accepted; no disk audio or transcript logs. */
class OpenAiTranscription(private val context: Context) {
    fun transcribe(pcm: ByteArray): String {
        require(pcm.size in 6400..960000 && pcm.size % 2 == 0)
        val key = SecureOpenAiStore(context).load() ?: error("API not configured")
        val boundary = "iskra-" + java.util.UUID.randomUUID().toString()
        val connection = URL("https://api.openai.com/v1/audio/transcriptions").openConnection() as HttpsURLConnection
        try {
            connection.instanceFollowRedirects = false
            connection.connectTimeout = 10000; connection.readTimeout = 25000
            connection.requestMethod = "POST"; connection.doOutput = true
            connection.setRequestProperty("Authorization", "Bearer $key")
            connection.setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
            connection.outputStream.use { out ->
                fun write(value: String) { out.write(value.toByteArray(Charsets.UTF_8)) }
                fun field(name: String, value: String) { write("--$boundary\r\nContent-Disposition: form-data; name=\"$name\"\r\n\r\n$value\r\n") }
                field("model", "gpt-4o-transcribe")
                field("language", "pl"); field("response_format", "json")
                field("prompt", "Rozmowa po polsku z domową asystentką ISKRA. Notatki, kalendarz, przypomnienia. Zachowaj dokładną treść, liczby i negacje.")
                write("--$boundary\r\nContent-Disposition: form-data; name=\"file\"; filename=\"command.wav\"\r\nContent-Type: audio/wav\r\n\r\n")
                out.write(wavHeader(pcm.size)); out.write(pcm); write("\r\n--$boundary--\r\n")
            }
            check(connection.responseCode in 200..299) { "Transcription HTTP ${connection.responseCode}" }
            val result = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText().take(16384) }
            return JSONObject(result).getString("text").trim().also { require(it.isNotBlank() && it.length <= 2000) }
        } finally { connection.disconnect() }
    }
    companion object {
        fun wavHeader(length: Int): ByteArray = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray()); putInt(36+length); put("WAVEfmt ".toByteArray()); putInt(16)
            putShort(1); putShort(1); putInt(16000); putInt(32000); putShort(2); putShort(16)
            put("data".toByteArray()); putInt(length)
        }.array()
    }
}
