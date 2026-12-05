package pl.emoaitab.app

import android.app.Instrumentation
import android.app.Activity
import android.os.Bundle

/** Debug-only checks. Never exports the API key, audio, profiles or camera frames. */
class DiagnosticsInstrumentation : Instrumentation() {
    override fun onCreate(arguments: Bundle?) { super.onCreate(arguments); start() }
    override fun onStart() {
        val results = Bundle()
        fun check(name: String, run: () -> String) {
            results.putString(name, runCatching(run).getOrElse { "FAIL: " + it.javaClass.simpleName + " " + it.message.orEmpty().take(100) })
        }
        check("weather_provider") { val data=WeatherClient().fetch("Warszawa","PL",0); "OK " + data.getString("location") + " " + data.getString("visualEffect") }
        check("news_provider") { val data=NewsClient().fetch("PL"); "OK headlines=" + data.getJSONArray("headlines").length() }
        check("ai_weather") { val data=DirectOpenAiClient(targetContext).ask("Jaka jest teraz pogoda w Warszawie?",null,"typed_question",false); "OK " + data.getString("visualEffect") + " " + data.getString("text") }
        check("ai_news") { val data=DirectOpenAiClient(targetContext).ask("Podaj najnowsze wiadomości z Polski.",null,"typed_question",false); "OK " + data.getString("visualEffect") + " " + data.getString("expression") }
        check("voice") { val voice=OpenAiVoice(targetContext); try { val bytes=voice.synthesize("Cześć! Tu ISKRA. Moje pikselowe oczy już wypatrują przygód!", "happy"); val size=bytes.size; bytes.fill(0); "OK bytes=$size" } finally { voice.close() } }
        check("face_models") { LocalFaceEngine(targetContext).use { "OK models loaded" } }
        finish(Activity.RESULT_OK, results)
    }
}
