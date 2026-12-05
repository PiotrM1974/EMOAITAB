package pl.emoaitab.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.URL
import javax.net.ssl.HttpsURLConnection

class DirectOpenAiClient(private val context: Context) {
    fun ask(text: String, image: String?, purpose: String, quiet: Boolean): JSONObject {
        val key = SecureOpenAiStore(context).load() ?: throw IOException("API not configured")
        val expressions = listOf("neutral", "curious", "happy", "surprised", "annoyed", "sad", "sleepy", "dizzy")
        val effects = listOf("none", "flower", "laugh", "music", "sleep", "wake", "celebrate", "stars", "professor")
        val properties = JSONObject().put("text", JSONObject().put("type", "string"))
            .put("expression", JSONObject().put("type", "string").put("enum", JSONArray(expressions)))
            .put("visualEffect", JSONObject().put("type", "string").put("enum", JSONArray(effects)))
        val schema = JSONObject().put("type", "object").put("properties", properties)
            .put("required", JSONArray(listOf("text", "expression", "visualEffect"))).put("additionalProperties", false)
        val content = JSONArray().put(JSONObject().put("type", "input_text").put("text", text))
        if (image != null) content.put(JSONObject().put("type", "input_image").put("image_url", image).put("detail", "auto"))
        val instructions = "Jesteś ISKRĄ, domową asystentką. Mów po polsku, naturalnie i krótko. Masz własne zdanie, możesz życzliwie żartować. Nie zmyślaj pogody ani wiadomości. Nie twierdź, że widzisz obraz, jeśli go nie otrzymałaś. Opisuj przedmioty z niepewnością, gdy zdjęcie nie daje pewności. Nie identyfikuj osoby na podstawie zdjęcia. Dobierz mimikę i efekt do odpowiedzi. " +
            (if (purpose == "resident_greeting") "Potwierdzono wejście wskazanego domownika. Przywitaj go jednym życzliwym zdaniem, bez zgadywania gdzie był. " else "") +
            (if (quiet) "Trwa cisza nocna: dobierz mimikę, visualEffect ustaw na none; tekst nie będzie wypowiadany." else "")
        val body = JSONObject().put("model", "gpt-4.1-mini").put("instructions", instructions)
            .put("input", JSONArray().put(JSONObject().put("role", "user").put("content", content)))
            .put("store", false).put("max_output_tokens", 600)
            .put("text", JSONObject().put("format", JSONObject().put("type", "json_schema")
                .put("name", "iskra_reaction").put("strict", true).put("schema", schema)))
        val connection = URL("https://api.openai.com/v1/responses").openConnection() as HttpsURLConnection
        try {
            connection.instanceFollowRedirects = false
            connection.connectTimeout = 10000
            connection.readTimeout = 35000
            connection.requestMethod = "POST"
            connection.setRequestProperty("Authorization", "Bearer $key")
            connection.setRequestProperty("Content-Type", "application/json")
            connection.doOutput = true
            connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            if (connection.responseCode !in 200..299) throw IOException("OpenAI HTTP ${connection.responseCode}")
            val raw = connection.inputStream.use { input ->
                val bytes = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(4096)
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    if (bytes.size() + count > 131072) throw IOException("Response too large")
                    bytes.write(buffer, 0, count)
                }
                bytes.toString("UTF-8")
            }
            val output = JSONObject(raw).optJSONArray("output") ?: throw IOException("No answer")
            val answer = StringBuilder()
            for (i in 0 until output.length()) {
                val item = output.getJSONObject(i)
                if (item.optString("type") != "message") continue
                val parts = item.optJSONArray("content") ?: continue
                for (j in 0 until parts.length()) {
                    val part = parts.getJSONObject(j)
                    if (part.optString("type") == "output_text") answer.append(part.getString("text"))
                }
            }
            return JSONObject(answer.toString()).also {
                require(it.getString("text").isNotBlank() && it.getString("text").length <= 1500)
                require(it.getString("expression") in expressions)
                require(it.getString("visualEffect") in effects)
                if (quiet) it.put("visualEffect", "none")
            }
        } finally { connection.disconnect() }
    }
}
