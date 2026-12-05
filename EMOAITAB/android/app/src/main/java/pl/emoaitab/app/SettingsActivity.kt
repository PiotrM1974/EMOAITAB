package pl.emoaitab.app

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.text.InputType
import android.view.WindowManager
import android.widget.*

class SettingsActivity : Activity() {
    private var receiver: UsbKeyReceiver? = null
    private lateinit var keyInput: EditText
    private lateinit var status: TextView
    private lateinit var usbStatus: TextView
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE or WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 32, 32, 32)
            setBackgroundColor(Color.rgb(16, 17, 20))
        }
        fun label(value: String) = TextView(this).apply { text = value; textSize = 18f; setTextColor(Color.WHITE); setPadding(0, 12, 0, 12) }
        content.addView(label("ISKRA · OpenAI na tablecie"))
        content.addView(label("Klucz jest szyfrowany na tym urządzeniu. Po konfiguracji komputer nie jest potrzebny. API jest rozliczane oddzielnie od ChatGPT."))
        keyInput = EditText(this).apply {
            hint = "Klucz OpenAI API"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            isSingleLine = true
            setTextColor(Color.WHITE)
            setHintTextColor(Color.GRAY)
        }
        content.addView(keyInput)
        status = label(if (SecureOpenAiStore(this).load() != null) "Klucz zapisany. Sprawdź połączenie pytaniem do ISKRY." else "Brak klucza API.")
        content.addView(status)
        status.contentDescription = "wynik-testu-openai"
        content.addView(Button(this).apply {
            text = "Sprawdź OpenAI: pogoda w Warszawie"
            setOnClickListener {
                isEnabled = false
                status.text = "Pobieram pogodę i przygotowuję odpowiedź…"
                Thread {
                    val result = runCatching { DirectOpenAiClient(applicationContext).ask("Jaka jest teraz pogoda w Warszawie w Polsce?", null, "typed_question", false) }
                    runOnUiThread {
                        if (!isDestroyed) {
                            status.text = result.fold({ it.getString("text") }, { "Test nie powiódł się. Sprawdź internet, klucz i środki API." })
                            isEnabled = true
                        }
                    }
                }.start()
            }
        })
        content.addView(Button(this).apply {
            text = "Zapisz klucz wpisany na tablecie"
            setOnClickListener {
                val key = keyInput.text.toString().trim()
                keyInput.setText("")
                runCatching { SecureOpenAiStore(this@SettingsActivity).save(key) }
                    .onSuccess { configured() }
                    .onFailure { status.text = "Nie zapisano. Sprawdź format klucza API." }
            }
        })
        usbStatus = label("Włącz odbiór USB, aby przesłać klucz z Windows.")
        content.addView(usbStatus)
        content.addView(Button(this).apply {
            text = "Włącz odbiór klucza przez USB (5 minut)"
            setOnClickListener { startReceiver() }
        })
        content.addView(label("Autostart: wybierz ISKRĘ jako ekran główny Androida. Uruchomi się po starcie i odblokowaniu tabletu."))
        content.addView(Button(this).apply {
            text = "Autostart / wybór ekranu głównego"
            setOnClickListener { startActivity(android.content.Intent(android.provider.Settings.ACTION_HOME_SETTINGS)) }
        })
        content.addView(Button(this).apply { text = "Wróć do ISKRY"; setOnClickListener { finish() } })
        setContentView(ScrollView(this).apply { addView(content) })
        startReceiver()
    }
    private fun startReceiver() {
        receiver?.close()
        receiver = null
        runCatching {
            UsbKeyReceiver({ key -> SecureOpenAiStore(applicationContext).save(key) }, { runOnUiThread { configured() } })
        }.onSuccess {
            receiver = it
            usbStatus.text = "Kod USB: ${it.code}\nWpisz go w panelu Windows. Ważny 5 minut, maksymalnie 5 prób."
            it.start()
        }.onFailure { usbStatus.text = "Nie można uruchomić odbioru USB. Zamknij i otwórz ustawienia ponownie." }
    }
    private fun configured() {
        status.text = "Klucz zapisany na tablecie. Połączenie z OpenAI nie zostało jeszcze sprawdzone."
        receiver?.close()
        usbStatus.text = "Odbiór USB zakończony. Możesz odłączyć komputer."
        setResult(RESULT_OK)
    }
    override fun onStop() {
        keyInput.setText("")
        receiver?.close()
        usbStatus.text = "Odbiór USB wyłączony. Włącz go ponownie, aby otrzymać nowy kod."
        super.onStop()
    }
    override fun onDestroy() { receiver?.close(); super.onDestroy() }
}
