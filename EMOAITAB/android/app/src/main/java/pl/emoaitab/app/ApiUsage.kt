package pl.emoaitab.app
import android.content.Context
import org.json.JSONObject

/** Local counters only: no prompts, keys, audio or response content. */
object ApiUsage {
    @Synchronized fun record(context: Context, input: Long, cached: Long, output: Long) {
        val prefs = context.getSharedPreferences("iskra-api-usage", 0)
        val edit = prefs.edit()
        for ((key, amount) in listOf("requests" to 1L, "input_tokens" to input, "cached_input_tokens" to cached, "output_tokens" to output)) {
            edit.putLong(key, prefs.getLong(key, 0) + amount.coerceAtLeast(0))
        }
        edit.apply()
    }
    fun summary(context: Context): JSONObject {
        val prefs = context.getSharedPreferences("iskra-api-usage", 0)
        return JSONObject().also { out ->
            for (key in listOf("requests", "input_tokens", "cached_input_tokens", "output_tokens")) out.put(key, prefs.getLong(key, 0))
            out.put("scope", "chat responses since counter installation; excludes transcription, speech and images priced separately")
        }
    }
}
