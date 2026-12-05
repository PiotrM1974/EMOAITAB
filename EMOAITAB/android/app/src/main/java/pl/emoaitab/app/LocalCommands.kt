package pl.emoaitab.app
import org.json.JSONObject

object LocalCommands {
    fun execute(text: String, tools: TabletTools): JSONObject? {
        val action = LocalCommandPolicy.action(text) ?: return null
        val answer = when (action) {
            "face" -> { tools.execute("return_to_face", JSONObject()); "Już jestem." }
            "battery" -> "Poziom baterii: ${tools.status().getInt("battery_percent")} procent."
            else -> {
                val volume = action.startsWith("volume")
                val field = if (volume) "volume_percent" else "brightness_percent"
                val state = tools.status()
                if (state.isNull(field)) "Podaj docelową jasność w procentach."
                else {
                    val target = (state.getInt(field) + if (action.endsWith("up")) 10 else -10).coerceIn(0, 100)
                    val result = tools.execute(if (volume) "set_volume" else "set_brightness", JSONObject().put("percent", target))
                    check(result.optBoolean("ok"))
                    if (volume) "Głośność: ${result.getInt(field)} procent." else "Jasność: ${result.getInt(field)} procent."
                }
            }
        }
        return JSONObject().put("text", answer).put("expression", "neutral").put("visualEffect", "none").put("offerMessages", false).put("handled_locally", true)
    }
}
