package pl.emoaitab.app

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlertDialog
import android.app.Activity
import android.graphics.Color
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageFormat
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.net.Uri
import android.os.Handler
import android.os.HandlerThread
import android.os.Build
import android.os.Bundle
import android.content.pm.PackageManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.IntentFilter
import android.util.Base64
import android.media.ImageReader
import android.view.Surface
import android.view.View
import android.view.WindowManager
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.webkit.JavascriptInterface
import org.json.JSONObject
import org.json.JSONArray
import java.io.IOException
import java.net.URL
import java.util.concurrent.Executors
import java.util.Locale
import java.util.UUID
import javax.net.ssl.HttpsURLConnection
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener

class MainActivity : Activity() {
    private lateinit var webView: WebView
    private val networkExecutor = Executors.newSingleThreadExecutor()
    private val appHost = "appassets.androidplatform.net"
    private val assetPrefix = "/assets/iskra/"
    private var voiceRequestPending = false
    private var pendingVisionQuestion: String? = null
    private var receiverRegistered = false
    private val openAiVoice by lazy { OpenAiVoice(applicationContext) }

    private var faceEngine: LocalFaceEngine? = null
    private var enrollmentName: String? = null
    @Volatile private var cameraPermissionWaiter: java.util.concurrent.CountDownLatch? = null
    private var enrollmentAttempts = 0
    private val enrollmentVectors = mutableListOf<FloatArray>()
    private val enrollmentHandler by lazy { Handler(mainLooper) }
    private var lastConversationAt = 0L
    private val lastMessageOffers = mutableMapOf<String, Long>()
    private val agendaPoll = object : Runnable {
        override fun run() {
            if (isDestroyed) return
            runCatching { checkAgenda() }
            enrollmentHandler.postDelayed(this, 30000)
        }
    }

    private val voiceReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: android.content.Intent?) {
            when (intent?.action) {
                DoorPresenceService.ACTION_PERSON_VISIBLE -> {
                    val id = intent.getStringExtra("personId").orEmpty().ifBlank { null }
                    MemoryDelivery.seen(id)
                    if (id != null && System.currentTimeMillis() - (lastMessageOffers[id] ?: 0L) > 60000) offerMessages(id, intent.getStringExtra("displayName").orEmpty())
                }
                IskraVoiceService.ACTION_STATE -> {
                    val state = intent.getStringExtra("state") ?: ""
                    if (state == "wake") lastConversationAt = System.currentTimeMillis()
                    if (this@MainActivity::webView.isInitialized) webView.evaluateJavascript("window.onIskraVoiceState?.(${JSONObject.quote(state)})", null)
                }
                IskraVoiceService.ACTION_QUESTION -> {
                    val text = intent.getStringExtra("text") ?: return
                    voiceRequestPending = true
                    if (this@MainActivity::webView.isInitialized) webView.evaluateJavascript("window.onIskraVoiceText?.(${JSONObject.quote(text)})", null)
                }
                DoorPresenceService.ACTION_PERSON_ENTERED -> {
                    val eventId = intent.getStringExtra("eventId") ?: return
                    val personId = intent.getStringExtra("personId") ?: return
                    val name = intent.getStringExtra("displayName") ?: return
                    if (this@MainActivity::webView.isInitialized) webView.evaluateJavascript(
                        "window.onResidentEntry?.(${JSONObject.quote(eventId)},${JSONObject.quote(personId)},${JSONObject.quote(name)})", null
                    )
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val tabletPrefs = getSharedPreferences("iskra-tablet", MODE_PRIVATE)
        if (tabletPrefs.contains("brightness")) window.attributes = window.attributes.apply {
            screenBrightness = tabletPrefs.getInt("brightness", 50).coerceIn(0, 100) / 100f
        }
        window.statusBarColor = Color.rgb(16, 17, 20)
        window.navigationBarColor = Color.rgb(16, 17, 20)

        webView = WebView(this).apply {
            setBackgroundColor(Color.rgb(16, 17, 20))
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                allowFileAccess = false
                allowContentAccess = false
                mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                mediaPlaybackRequiresUserGesture = true
                setSupportMultipleWindows(false)
            }
            addJavascriptInterface(AndroidGateway(), "AndroidGateway")
            webViewClient = object : WebViewClient() {
                override fun shouldInterceptRequest(view: WebView?, url: String?): WebResourceResponse {
                    val uri = runCatching { Uri.parse(url ?: "") }.getOrNull()
                    val path = uri?.encodedPath ?: ""
                    if (uri?.scheme != "https" || uri.host != appHost ||
                        !path.startsWith(assetPrefix) || path.contains("..") || path.contains('%')
                    ) return blockedResponse()

                    val assetPath = "iskra/" + path.removePrefix(assetPrefix)
                    return runCatching {
                        WebResourceResponse(mimeType(assetPath), "UTF-8", assets.open(assetPath))
                    }.getOrElse { WebResourceResponse("text/plain", "UTF-8", "Not found".byteInputStream()) }
                }

                override fun shouldOverrideUrlLoading(view: WebView?, url: String?): Boolean =
                    runCatching { Uri.parse(url).host != appHost }.getOrDefault(true)
            }
        }
        setContentView(webView)
        webView.post { applyImmersiveMode() }
        webView.loadUrl("https://$appHost/assets/iskra/index.html")
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(voiceReceiver, IntentFilter().apply {
            addAction(IskraVoiceService.ACTION_STATE)
            addAction(IskraVoiceService.ACTION_QUESTION)
            addAction(DoorPresenceService.ACTION_PERSON_ENTERED)
            addAction(DoorPresenceService.ACTION_PERSON_VISIBLE)
        }, Context.RECEIVER_NOT_EXPORTED)
        else @Suppress("DEPRECATION") registerReceiver(voiceReceiver, IntentFilter().apply {
            addAction(IskraVoiceService.ACTION_STATE)
            addAction(IskraVoiceService.ACTION_QUESTION)
            addAction(DoorPresenceService.ACTION_PERSON_ENTERED)
            addAction(DoorPresenceService.ACTION_PERSON_VISIBLE)
        })
        receiverRegistered = true
        requestWakeWordPermissionIfNeeded()
        resumeVoiceListener()
        AgendaReminderReceiver.schedule(this)
        enrollmentHandler.postDelayed(agendaPoll, 30000)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) applyImmersiveMode()
    }

    @Suppress("DEPRECATION")
    private fun applyImmersiveMode() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.insetsController?.let { controller ->
                controller.hide(android.view.WindowInsets.Type.systemBars())
                controller.systemBarsBehavior = android.view.WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        } else {
            window.decorView.systemUiVisibility =
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or View.SYSTEM_UI_FLAG_FULLSCREEN or
                View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
        }
    }

    override fun onBackPressed() {
        if (this::webView.isInitialized && webView.canGoBack()) webView.goBack() else super.onBackPressed()
    }

    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: android.content.Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == SETTINGS_REQUEST && resultCode == RESULT_OK && this::webView.isInitialized) {
            webView.evaluateJavascript("window.iskraApiConfigured=true;document.getElementById('api-key-status').textContent='Klucz zapisany na tablecie.';window.onEmoAiConfigured?.();", null)
        }
    }

    @Deprecated("Deprecated in Android API 33")
    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == AI_CAMERA_REQUEST) {
            cameraPermissionWaiter?.countDown()
        } else if (requestCode == CAMERA_REQUEST) {
            if (grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) captureObjectOnce()
            else { pendingVisionQuestion = null; AndroidGateway().startPresenceMonitor(); deliverAiResult(false, null) }
        } else if (requestCode == MICROPHONE_REQUEST) {
            if (grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) startVoiceService()
        } else if (requestCode == ENROLL_CAMERA_REQUEST) {
            if (grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) enrollmentName?.let(::beginEnrollment)
            else { enrollmentName = null; updateResidentStatus("Dostęp do kamery nie został przyznany.") }
        } else if (requestCode == PRESENCE_CAMERA_REQUEST) {
            if (grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) startDoorPresenceService()
        }
    }

    override fun onDestroy() {
        enrollmentHandler.removeCallbacksAndMessages(null)
        networkExecutor.shutdownNow()
        if (receiverRegistered) unregisterReceiver(voiceReceiver)
        openAiVoice.close()
        resumeVoiceListener()

        runCatching { faceEngine?.close() }
        if (this::webView.isInitialized) webView.destroy()
        super.onDestroy()
    }

    private fun requestWakeWordPermissionIfNeeded() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            startVoiceService()
            return
        }
        AlertDialog.Builder(this)
            .setTitle("Rozmowa po słowie ISKRA")
            .setMessage("Polski model Vosk nasłuchuje lokalnie i wysyła do AI wyłącznie wypowiedź po wykryciu słowa „ISKRA”. Dźwięk z czuwania nie opuszcza tabletu.")
            .setNegativeButton("Nie teraz", null)
            .setPositiveButton("Włącz nasłuch") { _, _ -> requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), MICROPHONE_REQUEST) }
            .show()
    }

    private fun startVoiceService() {
        val intent = android.content.Intent(this, IskraVoiceService::class.java)
        runCatching { if (Build.VERSION.SDK_INT >= 26) startForegroundService(intent) else startService(intent) }
    }

    private fun requestDoorCameraPermission() {
        if (checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            startDoorPresenceService()
            return
        }
        AlertDialog.Builder(this)
            .setTitle("Rozpoznawanie domowników przy drzwiach")
            .setMessage("Tylna kamera analizuje obraz wyłącznie na tablecie. Klatki nie są zapisywane ani wysyłane. Do zapamiętania służą zaszyfrowane profile twarzy.")
            .setNegativeButton("Nie teraz", null)
            .setPositiveButton("Włącz kamerę") { _, _ -> requestPermissions(arrayOf(Manifest.permission.CAMERA), PRESENCE_CAMERA_REQUEST) }
            .show()
    }

    private fun startDoorPresenceService() {
        val intent = android.content.Intent(this, DoorPresenceService::class.java)
        runCatching { if (Build.VERSION.SDK_INT >= 26) startForegroundService(intent) else startService(intent) }
    }

    private fun requestResidentEnrollment(rawName: String) {
        val name = rawName.trim().replace(Regex("\\s+"), " ")
        if (!name.matches(Regex("[\\p{L}\\p{N}][\\p{L}\\p{N} .'-]{0,79}"))) {
            updateResidentStatus("Wpisz imię lub nazwę domownika (do 80 znaków).")
            return
        }
        enrollmentName = name
        AlertDialog.Builder(this)
            .setTitle("Dodaj profil lokalnie")
            .setMessage("Aplikacja pobierze kilka klatek z tylnej kamery, aby utworzyć zaszyfrowany profil twarzy. Zdjęcia zostaną od razu usunięte z pamięci i nigdy nie będą wysyłane do OpenAI.")
            .setNegativeButton("Anuluj") { _, _ -> enrollmentName = null }
            .setOnCancelListener { enrollmentName = null }
            .setPositiveButton("Rozpocznij") { _, _ ->
                if (checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) beginEnrollment(name)
                else requestPermissions(arrayOf(Manifest.permission.CAMERA), ENROLL_CAMERA_REQUEST)
            }
            .show()
    }

    private fun beginEnrollment(name: String) {
        enrollmentName = name
        enrollmentAttempts = 0
        enrollmentVectors.clear()
        updateResidentStatus("Uruchamiam lokalny model. Ustaw twarz przed tylną kamerą tabletu…")
        networkExecutor.execute {
            val ready = runCatching { faceEngine ?: LocalFaceEngine(applicationContext).also { faceEngine = it } }
            runOnUiThread {
                if (ready.isSuccess) captureEnrollmentSample()
                else { enrollmentName = null; updateResidentStatus("Nie udało się uruchomić modeli. Sprawdź wolne miejsce w pamięci tabletu.") }
            }
        }
    }

    private fun captureEnrollmentSample() {
        val name = enrollmentName ?: return
        if (enrollmentVectors.size >= ENROLLMENT_REQUIRED_SAMPLES) {
            saveEnrolledPerson(name)
            return
        }
        if (enrollmentAttempts >= ENROLLMENT_MAX_ATTEMPTS) {
            enrollmentName = null
            updateResidentStatus("Nie zebrano dość wyraźnych ujęć. Ustaw twarz na wprost i spróbuj ponownie.")
            return
        }
        enrollmentAttempts++
        updateResidentStatus("Pobieram lokalne ujęcie ${enrollmentVectors.size + 1}/$ENROLLMENT_REQUIRED_SAMPLES…")
        captureObjectOnce(onCaptured = { bitmap ->
            if (bitmap == null) {
                scheduleEnrollmentRetry()
                return@captureObjectOnce
            }
            networkExecutor.execute {
                val vector = runCatching {
                    val engine = faceEngine ?: error("Face model unavailable")
                    val faces = engine.detect(bitmap)
                    if (faces.size != 1 || faces.first().confidence < 0.90f || faces.first().width < 70f) null
                    else engine.embedding(bitmap, faces.first())
                }.getOrNull()
                bitmap.recycle()
                runOnUiThread {
                    if (vector != null) enrollmentVectors.add(vector)
                    scheduleEnrollmentRetry()
                }
            }
        }, preferBackCamera = true)
    }

    private fun scheduleEnrollmentRetry() {
        val name = enrollmentName ?: return
        if (enrollmentVectors.size >= ENROLLMENT_REQUIRED_SAMPLES) saveEnrolledPerson(name)
        else enrollmentHandler.postDelayed({ captureEnrollmentSample() }, 500)
    }

    private fun saveEnrolledPerson(name: String) {
        try {
            val dimensions = enrollmentVectors.first().size
            val average = FloatArray(dimensions) { i -> enrollmentVectors.sumOf { it[i].toDouble() }.div(enrollmentVectors.size).toFloat() }
            val norm = kotlin.math.sqrt(average.sumOf { it.toDouble() * it.toDouble() }).toFloat().coerceAtLeast(1e-8f)
            for (i in average.indices) average[i] /= norm
            EntryPresenceStore(applicationContext).use { it.savePerson(UUID.randomUUID().toString().replace("-", ""), name, average) }
            updateResidentStatus("Profil $name zapisany lokalnie i zaszyfrowany.")
            startDoorPresenceService()
        } catch (_: Exception) {
            updateResidentStatus("Nie udało się zaszyfrować profilu twarzy.")
        } finally {
            enrollmentName = null
            enrollmentVectors.clear()
        }
    }

    private fun updateResidentStatus(message: String) {
        runOnUiThread {
            if (this::webView.isInitialized) webView.evaluateJavascript("window.onResidentStatus?.(${JSONObject.quote(message)})", null)
        }
    }

    private fun blockedResponse() = WebResourceResponse("text/plain", "UTF-8", "Blocked".byteInputStream())

    private fun mimeType(path: String): String = when (path.substringAfterLast('.', "").lowercase()) {
        "html" -> "text/html"
        "css" -> "text/css"
        "js", "mjs" -> "text/javascript"
        "json" -> "application/json"
        "svg" -> "image/svg+xml"
        "png" -> "image/png"
        "webp" -> "image/webp"
        else -> "application/octet-stream"
    }

    inner class AndroidGateway {
        @JavascriptInterface fun setQuietHours(start: String, end: String) {
            val valid = Regex("([01][0-9]|2[0-3]):[0-5][0-9]")
            if (valid.matches(start) && valid.matches(end)) getSharedPreferences("iskra-quiet", MODE_PRIVATE).edit().putString("start", start).putString("end", end).apply()
        }
        @JavascriptInterface fun isPaired(): Boolean = SecureOpenAiStore(applicationContext).load() != null
        @JavascriptInterface fun resumeVoiceListener() = this@MainActivity.resumeVoiceListener()

        @JavascriptInterface fun startPresenceMonitor() {
            runOnUiThread {
                val hasProfiles = runCatching { EntryPresenceStore(applicationContext).use { store -> store.people.any { it.embedding != null } } }.getOrDefault(false)
                if (hasProfiles) requestDoorCameraPermission()
            }
        }

        @JavascriptInterface fun listPeople(): String = runCatching {
            JSONArray().also { array ->
                EntryPresenceStore(applicationContext).use { store ->
                    store.people.forEach { person ->
                        array.put(JSONObject().put("personId", person.personId).put("displayName", person.displayName).put("presence", person.presence))
                    }
                }
            }.toString()
        }.getOrDefault("[]")

        @JavascriptInterface fun requestResidentGreeting(eventId: String, personId: String, displayName: String, quietHours: Boolean) {
            if (!isTrustedAppPage() || !eventId.matches(Regex("[A-Za-z0-9_-]{1,120}")) || !personId.matches(Regex("[A-Za-z0-9_-]{1,120}")) || displayName.isBlank() || displayName.length > 80) return
            networkExecutor.execute {
                val answer = runCatching { askService("Domownik $displayName właśnie przekroczył próg od zewnątrz. Przywitaj go krótko.", null, "resident_greeting", quietHours) }
                runCatching { EntryPresenceStore(applicationContext).use { it.finishGreeting(eventId) } }
                val result = answer.getOrElse { JSONObject().put("ok", false).put("error", "ai_unavailable") }
                if (answer.isSuccess) result.put("ok", true)
                runOnUiThread {
                    if (this@MainActivity::webView.isInitialized) webView.evaluateJavascript("window.onPresenceGreeting?.(${result},${quietHours})", null)
                }
            }
        }

        @JavascriptInterface fun speakGreeting(text: String) {
            if (!isTrustedAppPage() || text.isBlank() || text.length > 1500) return
            runOnUiThread {
                sendBroadcast(android.content.Intent(IskraVoiceService.ACTION_PAUSE).setPackage(packageName))
                openAiVoice.speak(text, "happy", canPlay = { !quietHoursNow() }) { resumeVoiceListener() }
            }
        }

        @JavascriptInterface fun enrollPerson(name: String) {
            runOnUiThread {
                if (!isTrustedAppPage()) return@runOnUiThread
                requestResidentEnrollment(name)
            }
        }

        @JavascriptInterface fun deletePerson(personId: String) {
            if (!personId.matches(Regex("[A-Za-z0-9_-]{1,120}"))) return
            runCatching { EntryPresenceStore(applicationContext).use { it.deletePerson(personId) } }
            runOnUiThread {
                val hasProfiles = runCatching { EntryPresenceStore(applicationContext).use { store -> store.people.any { it.embedding != null } } }.getOrDefault(false)
                if (hasProfiles) startDoorPresenceService()
                else stopService(android.content.Intent(this@MainActivity, DoorPresenceService::class.java))
            }
        }

        @JavascriptInterface fun sendText(text: String) {
            if (text.isBlank() || text.length > 1000) return
            lastConversationAt = System.currentTimeMillis()
            MemoryDelivery.confirm(text)
            networkExecutor.execute {
                val response = runCatching { askService(text) }
                deliverAiResult(response.isSuccess, response.getOrNull())
            }
        }

        @JavascriptInterface fun confirmObjectView() {
            runOnUiThread {
                if (!isTrustedAppPage()) return@runOnUiThread
                AlertDialog.Builder(this@MainActivity)
                    .setTitle("Pokaż przedmiot ISKRZE?")
                    .setMessage("Aplikacja zrobi jedno zdjęcie i prześle je przez HTTPS do OpenAI, aby odpowiedzieć, co trzymasz. Zdjęcie nie zostanie zapisane na tablecie.")
                    .setNegativeButton("Anuluj", null)
                    .setPositiveButton("Zrób jedno zdjęcie") { _, _ ->
                        webView.evaluateJavascript("window.onEmoAiPending?.()", null)
                        captureObjectOnce()
                    }
                    .show()
            }
        }

        @JavascriptInterface fun openSettings() {
            runOnUiThread {
                if (!isTrustedAppPage()) return@runOnUiThread
                startActivityForResult(android.content.Intent(this@MainActivity, SettingsActivity::class.java), SETTINGS_REQUEST)
            }
        }

        @JavascriptInterface fun openWifiUpdate() {
            runOnUiThread {
                if (isTrustedAppPage()) startActivity(android.content.Intent(this@MainActivity, WifiUpdateActivity::class.java))
            }
        }
    }

    private fun isTrustedAppPage(): Boolean =
        webView.url?.startsWith("https://$appHost$assetPrefix") == true

    private fun askService(text: String, imageDataUrl: String? = null, purpose: String = if (imageDataUrl == null) "typed_question" else "object_question", quietHours: Boolean = false): JSONObject {
        return DirectOpenAiClient(applicationContext, TabletTools(this, ::captureForAiTool), rememberConversation = true).ask(text, imageDataUrl, purpose, quietHours)
    }

    private fun captureForAiTool(): String {
        check(enrollmentName == null) { "enrollment_in_progress" }
        check(!isDestroyed && !isFinishing && (webView.hasWindowFocus() || ContentActivity.visible)) { "camera_requires_foreground" }
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            val waiter = java.util.concurrent.CountDownLatch(1)
            cameraPermissionWaiter = waiter
            runOnUiThread { if (!isDestroyed) requestPermissions(arrayOf(Manifest.permission.CAMERA), AI_CAMERA_REQUEST) else waiter.countDown() }
            try { waiter.await(45, java.util.concurrent.TimeUnit.SECONDS) } finally { cameraPermissionWaiter = null }
            check(checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) { "camera_permission_missing" }
        }
        stopService(android.content.Intent(this, DoorPresenceService::class.java))
        try {
            Thread.sleep(500) // Allow the presence service to release Camera2.
            val rotation = when (windowManager.defaultDisplay.rotation) {
                Surface.ROTATION_90 -> 90
                Surface.ROTATION_180 -> 180
                Surface.ROTATION_270 -> 270
                else -> 0
            }
            return FrontCameraCapture.capture(applicationContext, rotation)
        } finally {
            runOnUiThread { if (!isDestroyed && !isFinishing) AndroidGateway().startPresenceMonitor() }
        }
    }

    private fun askLegacyService(text: String, imageDataUrl: String? = null, purpose: String = "typed_question", quietHours: Boolean = false): JSONObject {
        val pairing = SecureDeviceStore(applicationContext).load() ?: throw IOException("Not paired")
        val connection = URL(pairing.endpoint + "/v1/ask").openConnection() as? HttpsURLConnection
            ?: throw IOException("HTTPS is required")
        connection.instanceFollowRedirects = false
        connection.connectTimeout = 10_000
        connection.readTimeout = 35_000
        connection.requestMethod = "POST"
        connection.setRequestProperty("Authorization", "Bearer ${pairing.deviceToken}")
        connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
        connection.setRequestProperty("Accept", "application/json")
        connection.doOutput = true
        val payload = JSONObject().put("purpose", purpose).put("text", text.trim())
        if (purpose == "resident_greeting") {
            val personName = Regex("Domownik (.+?) właśnie przekroczył").find(text)?.groupValues?.getOrNull(1) ?: throw IOException("Invalid resident greeting")
            payload.put("personName", personName).put("quietHours", quietHours)
        }
        if (imageDataUrl != null) payload.put("imageDataUrl", imageDataUrl)
        val body = payload.toString()
        try {
            connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val statusCode = connection.responseCode
            if (statusCode !in 200..299) throw IOException("AI request failed")
            val response = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText().take(16_384) }
            return JSONObject(response).also { require(it.getString("text").length <= 8000) }
        } finally {
            connection.disconnect()
        }
    }

    private fun deliverAiResult(ok: Boolean, result: JSONObject?) {
        val recipient = result?.optString("private_recipient").orEmpty()
        if (recipient.isNotEmpty() && !MemoryDelivery.authorized(recipient)) {
            deliverAiResult(false, null)
            return
        }
        val payload = (result ?: JSONObject()).put("ok", ok)
        runOnUiThread {
            if (this::webView.isInitialized) webView.evaluateJavascript("window.onEmoAiResponse?.(${payload})", null)
            if (VoiceEnrollmentActivity.visible) { voiceRequestPending = false; openAiVoice.stop(); return@runOnUiThread }
            if (voiceRequestPending) {
                voiceRequestPending = false
                if (ok) {
                    var completedPlayback = false
                    openAiVoice.speak(result?.optString("text").orEmpty(), result?.optString("expression").orEmpty(), onStart = {
                        webView.evaluateJavascript("window.onEmoAiResponse?.(${payload});window.onIskraSpeechStart?.();", null)
                    }, canPlay = { recipient.isEmpty() || MemoryDelivery.authorized(recipient) }, onComplete = {
                        completedPlayback = true
                        result?.optJSONArray("message_ids")?.let { ids -> LocalAgenda(this).use { store -> for (i in 0 until ids.length()) store.mark(ids.getString(i), "delivered") } }
                    }) {
                        webView.evaluateJavascript("window.onIskraSpeechEnd?.();", null)
                        resumeVoiceListener(followUp = completedPlayback)
                    }
                } else resumeVoiceListener()
            }
        }
    }

    private fun resumeVoiceListener(followUp: Boolean = false) {
        sendBroadcast(android.content.Intent(IskraVoiceService.ACTION_RESUME).setPackage(packageName).putExtra("followup", followUp))
    }

    private fun canAnnounce(): Boolean = !isDestroyed && webView.hasWindowFocus() && !quietHoursNow() &&
        !voiceRequestPending && !openAiVoice.isBusy && System.currentTimeMillis() - lastConversationAt > 15000

    private fun announce(text: String, completed: () -> Unit = {}) {
        sendBroadcast(android.content.Intent(IskraVoiceService.ACTION_PAUSE).setPackage(packageName))
        openAiVoice.speak(text.take(1500), "curious", canPlay = { !quietHoursNow() && !isDestroyed }, onComplete = completed) { resumeVoiceListener() }
    }

    private fun checkAgenda() {
        AgendaReminderReceiver.notifyDue(this)
        if (!canAnnounce()) return
        val due = LocalAgenda(this).use { it.due(true) }
        if (due.length() > 0) {
            val item = due.getJSONObject(0)
            val whenText = java.time.OffsetDateTime.parse(item.getString("due_at")).format(java.time.format.DateTimeFormatter.ofPattern("d MMMM 'o' HH:mm", Locale.forLanguageTag("pl-PL")))
            announce("Przypomnienie: ${item.getString("text")}. Termin: $whenText.") {
                LocalAgenda(this).use { it.mark(item.getString("id"), "delivered") }
            }
        }
    }

    private fun offerMessages(personId: String, name: String) {
        if (!canAnnounce()) return
        val messages = LocalAgenda(this).use { it.messages(personId) }
        if (messages.length() == 0) return
        MemoryDelivery.offer(personId)
        lastMessageOffers[personId] = System.currentTimeMillis()
        announce("$name, mam dla ciebie wiadomości. Czy je odczytać? Powiedz: ISKRA, odczytaj wiadomości.")
    }

    private fun quietHoursNow(): Boolean {
        val settings = getSharedPreferences("iskra-quiet", MODE_PRIVATE)
        fun minute(value: String): Int = value.substringBefore(':').toInt() * 60 + value.substringAfter(':').toInt()
        val start = minute(settings.getString("start", "22:00")!!)
        val end = minute(settings.getString("end", "08:00")!!)
        val time = java.time.ZonedDateTime.now(java.time.ZoneId.of("Europe/Warsaw"))
        val now = time.hour * 60 + time.minute
        return start == end || if (start < end) now >= start && now < end else now >= start || now < end
    }

    private fun askAboutObject(jpegBase64: String) {
        networkExecutor.execute {
            val question = pendingVisionQuestion ?: "Opisz krótko przedmiot widoczny na zdjęciu. Jeśli nie da się go rozpoznać, powiedz to wprost."
            pendingVisionQuestion = null
            val result = runCatching { askService(question, "data:image/jpeg;base64,$jpegBase64") }

            deliverAiResult(result.isSuccess, result.getOrNull())
        }
    }

    @SuppressLint("MissingPermission")
    private fun captureObjectOnce(onCaptured: ((Bitmap?) -> Unit)? = null, preferBackCamera: Boolean = false) {
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.CAMERA), if (onCaptured != null) ENROLL_CAMERA_REQUEST else CAMERA_REQUEST)
            return
        }
        val thread = HandlerThread("emoaitab-object-camera").apply { start() }
        val handler = Handler(thread.looper)
        try {
            val manager = getSystemService(CAMERA_SERVICE) as CameraManager
            val ids = manager.cameraIdList
            val wantedFacing = if (preferBackCamera) android.hardware.camera2.CameraCharacteristics.LENS_FACING_BACK
                else android.hardware.camera2.CameraCharacteristics.LENS_FACING_FRONT
            val cameraId = ids.firstOrNull { id ->
                manager.getCameraCharacteristics(id).get(android.hardware.camera2.CameraCharacteristics.LENS_FACING) ==
                    wantedFacing
            } ?: ids.first()
            val characteristics = manager.getCameraCharacteristics(cameraId)
            val sizes = characteristics.get(android.hardware.camera2.CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
                ?.getOutputSizes(ImageFormat.JPEG)?.toList().orEmpty()
            val size = sizes.filter { it.width <= 1920 && it.height <= 1080 }
                .maxByOrNull { it.width * it.height } ?: sizes.minByOrNull { it.width * it.height }
                ?: throw IOException("Camera does not support JPEG capture")
            val reader = ImageReader.newInstance(size.width, size.height, ImageFormat.JPEG, 2)
            var camera: CameraDevice? = null
            var session: CameraCaptureSession? = null
            var finished = false
            fun cleanup() {
                if (finished) return
                finished = true
                session?.close()
                camera?.close()
                reader.close()
                thread.quitSafely()
                if (onCaptured == null) runOnUiThread { AndroidGateway().startPresenceMonitor() }
            }
            reader.setOnImageAvailableListener({ source ->
                val image = source.acquireLatestImage() ?: return@setOnImageAvailableListener
                val bytes = try {
                    val buffer = image.planes[0].buffer
                    ByteArray(buffer.remaining()).also { buffer.get(it) }
                } finally { image.close() }
                cleanup()
                if (onCaptured != null) onCaptured(BitmapFactory.decodeByteArray(bytes, 0, bytes.size))
                else askAboutObject(Base64.encodeToString(bytes, Base64.NO_WRAP))
            }, handler)
            manager.openCamera(cameraId, object : CameraDevice.StateCallback() {
                override fun onOpened(device: CameraDevice) {
                    camera = device
                    device.createCaptureSession(listOf(reader.surface), object : CameraCaptureSession.StateCallback() {
                        override fun onConfigured(configured: CameraCaptureSession) {
                            session = configured
                            val request = device.createCaptureRequest(CameraDevice.TEMPLATE_STILL_CAPTURE).apply {
                                addTarget(reader.surface)
                                val sensor = characteristics.get(android.hardware.camera2.CameraCharacteristics.SENSOR_ORIENTATION) ?: 0
                                val rotation = when (windowManager.defaultDisplay.rotation) {
                                    Surface.ROTATION_90 -> 90
                                    Surface.ROTATION_180 -> 180
                                    Surface.ROTATION_270 -> 270
                                    else -> 0
                                }
                                val front = characteristics.get(android.hardware.camera2.CameraCharacteristics.LENS_FACING) ==
                                    android.hardware.camera2.CameraCharacteristics.LENS_FACING_FRONT
                                set(CaptureRequest.JPEG_ORIENTATION, if (front) (sensor + rotation) % 360 else (sensor - rotation + 360) % 360)
                                set(CaptureRequest.JPEG_QUALITY, 60.toByte())
                            }.build()
                            configured.capture(request, object : CameraCaptureSession.CaptureCallback() {
                                override fun onCaptureFailed(s: CameraCaptureSession, r: CaptureRequest, f: android.hardware.camera2.CaptureFailure) {
                                    cleanup()
                                    if (onCaptured != null) onCaptured(null) else deliverAiResult(false, null)
                                }
                            }, handler)
                        }
                        override fun onConfigureFailed(s: CameraCaptureSession) {
                            cleanup()
                            if (onCaptured != null) onCaptured(null) else deliverAiResult(false, null)
                        }
                    }, handler)
                }
                override fun onDisconnected(device: CameraDevice) { camera = device; cleanup(); if (onCaptured != null) onCaptured(null) else deliverAiResult(false, null) }
                override fun onError(device: CameraDevice, error: Int) { camera = device; cleanup(); if (onCaptured != null) onCaptured(null) else deliverAiResult(false, null) }
            }, handler)
        } catch (_: Exception) {
            thread.quitSafely()
            if (onCaptured == null) runOnUiThread { AndroidGateway().startPresenceMonitor() }
            if (onCaptured != null) onCaptured(null) else deliverAiResult(false, null)
        }
    }

    private companion object {
        const val SETTINGS_REQUEST = 1001
        const val CAMERA_REQUEST = 1002
        const val MICROPHONE_REQUEST = 1003
        const val ENROLL_CAMERA_REQUEST = 1004
        const val PRESENCE_CAMERA_REQUEST = 1005
        const val AI_CAMERA_REQUEST = 1006
        const val ENROLLMENT_REQUIRED_SAMPLES = 3
        const val ENROLLMENT_MAX_ATTEMPTS = 10
    }
}
