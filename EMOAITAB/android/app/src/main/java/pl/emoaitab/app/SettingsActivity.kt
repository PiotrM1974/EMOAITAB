package pl.emoaitab.app

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.text.InputType
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import org.json.JSONObject
import java.io.IOException
import java.net.URI
import java.net.URL
import javax.net.ssl.HttpsURLConnection

class SettingsActivity : Activity() {
    private lateinit var serviceInput: EditText
    private lateinit var pairingCodeInput: EditText
    private lateinit var apiKeyInput: EditText
    private lateinit var saveButton: Button
    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        val stored = SecureDeviceStore(this).load()
        serviceInput = field("Adres prywatnej usługi (https://…)", InputType.TYPE_TEXT_VARIATION_URI).apply { setText(stored?.endpoint.orEmpty()) }
        pairingCodeInput = field("Jednorazowy kod parowania", InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD)
        apiKeyInput = field("Klucz OpenAI API", InputType.TYPE_TEXT_VARIATION_PASSWORD)
        status = TextView(this).apply {
            setTextColor(Color.rgb(188, 190, 195))
            textSize = 14f
            text = "Klucz zostanie przesłany bezpośrednio przez TLS do prywatnej usługi i nie będzie zapisany w aplikacji. API OpenAI rozlicza się oddzielnie od ChatGPT."
        }
        saveButton = Button(this).apply {
            text = "Zapisz i połącz"
            setOnClickListener { pairAndSaveKey() }
        }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 28, 24, 24)
            setBackgroundColor(Color.rgb(16, 17, 20))
            addView(TextView(this@SettingsActivity).apply {
                text = "EMOAITAB · OpenAI"
                textSize = 24f
                setTextColor(Color.WHITE)
            })
            addView(serviceInput, rowParams())
            addView(pairingCodeInput, rowParams())
            addView(apiKeyInput, rowParams())
            addView(status, rowParams())
            addView(saveButton, rowParams())
        }
        setContentView(ScrollView(this).apply { addView(content) })
    }

    override fun onStop() {
        apiKeyInput.setText("")
        pairingCodeInput.setText("")
        super.onStop()
    }

    private fun field(hintText: String, variation: Int) = EditText(this).apply {
        hint = hintText
        setTextColor(Color.WHITE)
        setHintTextColor(Color.GRAY)
        textSize = 15f
        inputType = InputType.TYPE_CLASS_TEXT or variation
        isSingleLine = true
        imeOptions = EditorInfo.IME_ACTION_DONE
    }

    private fun rowParams() = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
        bottomMargin = (resources.displayMetrics.density * 14).toInt()
    }

    private fun pairAndSaveKey() {
        val endpoint = runCatching { normalizeEndpoint(serviceInput.text.toString()) }.getOrElse {
            status.text = "Wpisz poprawny adres usługi HTTPS."
            return
        }
        val code = pairingCodeInput.text.toString().trim()
        val apiKey = apiKeyInput.text.toString().trim()
        apiKeyInput.setText("")
        pairingCodeInput.setText("")
        if (code.length !in 8..128 || code.any { it.isWhitespace() }) {
            status.text = "Kod parowania jest nieprawidłowy."
            return
        }
        if (!apiKey.startsWith("sk-") || apiKey.length !in 24..512 || apiKey.any { it.isWhitespace() }) {
            status.text = "Sprawdź klucz OpenAI API."
            return
        }

        saveButton.isEnabled = false
        status.text = "Łączę się z prywatną usługą…"
        Thread {
            var token: String? = null
            try {
                val paired = request(endpoint, "/v1/pair", "POST", JSONObject().put("pairingCode", code))
                token = paired.getString("deviceToken").also { require(it.length in 24..512) }
                request(endpoint, "/v1/openai-key", "PUT", JSONObject().put("apiKey", apiKey), token)
                SecureDeviceStore(applicationContext).save(endpoint, token)
                runOnUiThread {
                    status.text = "Połączono. Klucz jest przechowywany wyłącznie przez usługę."
                    setResult(RESULT_OK)
                    Toast.makeText(this, "EMOAITAB połączony.", Toast.LENGTH_SHORT).show()
                    finish()
                }
            } catch (_: Exception) {
                if (token != null) runCatching { request(endpoint, "/v1/devices/current", "DELETE", null, token) }
                runOnUiThread {
                    status.text = "Nie udało się połączyć. Sprawdź HTTPS, kod, klucz i dostępność usługi."
                    saveButton.isEnabled = true
                }
            } finally {
                apiKey.toCharArray().fill('\u0000')
            }
        }.start()
    }

    private fun normalizeEndpoint(value: String): String {
        val uri = URI(value.trim())
        require(uri.scheme.equals("https", true) && !uri.host.isNullOrBlank())
        require(uri.userInfo == null && uri.query == null && uri.fragment == null)
        require(uri.rawPath.isNullOrEmpty() || uri.rawPath == "/")
        return URI("https", uri.rawAuthority, uri.path.trimEnd('/').ifEmpty { "/" }, null, null).toASCIIString().trimEnd('/')
    }

    private fun request(endpoint: String, path: String, method: String, body: JSONObject?, bearer: String? = null): JSONObject {
        val connection = URL(endpoint + path).openConnection() as? HttpsURLConnection ?: throw IOException("HTTPS is required")
        connection.instanceFollowRedirects = false
        connection.connectTimeout = 10_000
        connection.readTimeout = 15_000
        connection.requestMethod = method
        connection.setRequestProperty("Accept", "application/json")
        if (bearer != null) connection.setRequestProperty("Authorization", "Bearer $bearer")
        if (body != null) {
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
        }
        try {
            val statusCode = connection.responseCode
            if (statusCode !in 200..299) throw IOException("Service status $statusCode")
            val response = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText().take(16_384) }
            return if (response.isBlank()) JSONObject() else JSONObject(response)
        } finally {
            connection.disconnect()
        }
    }
}
