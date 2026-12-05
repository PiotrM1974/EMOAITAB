package pl.emoaitab.app

import android.app.Activity
import android.content.*
import android.graphics.Color
import android.os.*
import android.widget.*

class VoiceEnrollmentActivity : Activity() {
    private lateinit var sentence: TextView
    private lateinit var status: TextView
    private lateinit var voice: OpenAiVoice
    private val handler = Handler(Looper.getMainLooper())
    private var personId = ""
    private var started = false
    private var finished = false
    private var stage = 0
    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            stage = intent?.getIntExtra("count", 0) ?: 0
            when (intent?.getStringExtra("status")) {
                "sample_saved" -> prompt(false)
                "retry" -> prompt(true)
                "done" -> {
                    finished = true; status.text = "Zapisano pięć próbek. Wzorzec głosu jest zaszyfrowany na tablecie."
                    sentence.text = "Gotowe!"
                    voice.speak("Gotowe. Zapisałam wzorzec twojego głosu.") { finish() }
                }
                "error" -> { finished = true; status.text = "Nie udało się zebrać pięciu próbek. Spróbuj ponownie w cichszym miejscu."; sentence.text = "Wzorzec nie został zapisany." }
                "cancelled" -> { finished = true; finish() }
            }
        }
    }
    override fun onCreate(state: Bundle?) {
        super.onCreate(state); visible = true
        ConversationFace.end(this)
        personId = intent.getStringExtra("personId").orEmpty()
        val name = intent.getStringExtra("name").orEmpty()
        voice = OpenAiVoice(applicationContext)
        val layout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(40,40,40,40); setBackgroundColor(Color.rgb(12,24,30)) }
        layout.addView(TextView(this).apply { text = "ISKRA · Uczę się głosu: $name"; textSize = 26f; setTextColor(Color.WHITE) })
        status = TextView(this).apply { textSize = 22f; setTextColor(Color.CYAN); setPadding(0,30,0,30) }; layout.addView(status)
        sentence = TextView(this).apply { textSize = 30f; setTextColor(Color.WHITE) }; layout.addView(sentence, LinearLayout.LayoutParams(-1,0,1f))
        layout.addView(Button(this).apply { text = "Anuluj uczenie i wróć do ISKRY"; setOnClickListener { finish() } })
        setContentView(layout); window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(receiver, IntentFilter(IskraVoiceService.ACTION_ENROLL_PROGRESS), Context.RECEIVER_NOT_EXPORTED)
        else @Suppress("DEPRECATION") registerReceiver(receiver, IntentFilter(IskraVoiceService.ACTION_ENROLL_PROGRESS))
        sendBroadcast(Intent(IskraVoiceService.ACTION_PAUSE).setPackage(packageName))
        handler.postDelayed({ prompt(false) }, 1000)
    }
    private fun prompt(retry: Boolean) {
        if (isDestroyed || finished) return
        val number = stage.coerceIn(0,4)
        sentence.text = SENTENCES[number]
        status.text = "Zdanie ${number+1} z 5. ${if(retry) "Powtórz spokojnie całe zdanie." else "Za chwilę przeczytaj zdanie na głos."}"
        if (started) {
            status.text = "SŁUCHAM CAŁY CZAS — zdanie ${number+1} z 5. ${if(retry) "Powtórz całe zdanie." else "Przeczytaj kolejne zdanie."}"
            return // No TTS and no microphone pause between training sentences.
        }
        voice.speak(if(retry) "Przeczytaj jeszcze raz całe zdanie, spokojnie i wyraźnie." else "Przeczytaj zdanie numer ${number+1}, które widzisz na ekranie.") {
            if (!isDestroyed && !finished) {
                status.text = "SŁUCHAM — zdanie ${number+1} z 5"
                sendBroadcast(Intent(if(started) IskraVoiceService.ACTION_ENROLL_NEXT else IskraVoiceService.ACTION_ENROLL_VOICE).setPackage(packageName).putExtra("personId", personId))
                started = true
            }
        }
    }
    override fun onDestroy() {
        visible = false; handler.removeCallbacksAndMessages(null); voice.close(); unregisterReceiver(receiver)
        if (!finished) sendBroadcast(Intent(IskraVoiceService.ACTION_ENROLL_CANCEL).setPackage(packageName))
        sendBroadcast(Intent(IskraVoiceService.ACTION_RESUME).setPackage(packageName))
        super.onDestroy()
    }
    override fun onStop() {
        if (!finished && !isChangingConfigurations) { voice.stop(); sendBroadcast(Intent(IskraVoiceService.ACTION_ENROLL_CANCEL).setPackage(packageName)) }
        super.onStop()
    }
    companion object {
        @Volatile var visible = false
        val SENTENCES = arrayOf(
            "Dzisiaj rano otworzyłem okno i zobaczyłem jasne niebo nad naszym domem.",
            "Na kuchennym stole stoją cztery kubki oraz dzbanek ciepłej herbaty z cytryną.",
            "Po południu wybieramy się razem na spokojny spacer do pobliskiego parku.",
            "Lubię słuchać muzyki i rozmawiać z bliskimi o ciekawych planach na weekend.",
            "Iskra poznaje teraz mój głos aby łatwiej odróżniać mnie od pozostałych domowników."
        )
    }
}
