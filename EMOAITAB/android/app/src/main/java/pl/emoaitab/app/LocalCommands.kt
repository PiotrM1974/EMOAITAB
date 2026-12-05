package pl.emoaitab.app
import org.json.JSONObject

object LocalCommands {
    fun execute(text: String, tools: TabletTools): JSONObject? {
        val action = LocalCommandPolicy.action(text) ?: return null
        val answer = when (action) {
            "identify_speaker" -> LocalCommandPolicy.identity(VoiceIdentity.currentName(), ConversationFace.current()?.name, VoiceIdentity.sampleTooShort())
            "introduce" -> LocalCommandPolicy.introduction(VoiceIdentity.current() != null)
            "youtube_close", "youtube_pause", "youtube_resume" -> {
                val actionName = action.removePrefix("youtube_")
                val result = tools.execute("control_youtube", JSONObject().put("action", actionName))
                if (!result.optBoolean("ok")) "Nie mam teraz filmu YouTube do sterowania."
                else when(actionName) { "close" -> "Wracam do swojego ekranu."; "pause" -> "Film wstrzymany."; else -> "Wznawiam film." }
            }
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
    fun introduction(): JSONObject = JSONObject().put("text", LocalCommandPolicy.introduction(VoiceIdentity.current() != null))
        .put("expression", "neutral").put("visualEffect", "none").put("offerMessages", false).put("handled_locally", true)
}
