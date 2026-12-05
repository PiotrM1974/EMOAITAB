package pl.emoaitab.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import org.json.JSONObject
import org.vosk.Model
import org.vosk.Recognizer
import org.vosk.android.RecognitionListener
import org.vosk.android.SpeechService
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.Executors
import java.util.zip.ZipInputStream

/** Local always-on wake-word listener. Audio is decoded on-device and never uploaded. */
class IskraVoiceService : Service(), RecognitionListener {
    private val worker = Executors.newSingleThreadExecutor()
    private var model: Model? = null
    private var recognizer: Recognizer? = null
    private var speech: SpeechService? = null
    private var wakeWindowUntil = 0L
    private var awaitingQuestion = false
    private var questionPending = false

    override fun onCreate() {
        super.onCreate()
        startForegroundCompat()
        val controlFilter = android.content.IntentFilter().apply { addAction(ACTION_RESUME); addAction(ACTION_PAUSE) }
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(resumeReceiver, controlFilter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            registerReceiver(resumeReceiver, controlFilter)
        }
        worker.execute { initializeRecognizer() }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY
    override fun onBind(intent: Intent?): IBinder? = null

    private fun startForegroundCompat() {
        val manager = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(NotificationChannel(CHANNEL_ID, "Słowo aktywujące ISKRA", NotificationManager.IMPORTANCE_LOW))
        }
        val notification = if (Build.VERSION.SDK_INT >= 26) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION") Notification.Builder(this)
        }.setSmallIcon(android.R.drawable.ic_lock_silent_mode_off)
            .setContentTitle("EMOAITAB nasłuchuje lokalnie")
            .setContentText("Powiedz „ISKRA”, aby rozpocząć rozmowę")
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        } else startForeground(NOTIFICATION_ID, notification)
    }

    private fun initializeRecognizer() {
        try {
            val directory = File(filesDir, "vosk-model-small-pl-0.22")
            val marker = File(directory, ".emoaitab-ready")
            if (!marker.exists()) extractModel(directory)
            val loadedModel = Model(directory.absolutePath)
            model = loadedModel
            val loadedRecognizer = Recognizer(loadedModel, SAMPLE_RATE)
            recognizer = loadedRecognizer
            speech = SpeechService(loadedRecognizer, SAMPLE_RATE).also { it.startListening(this) }
            sendBroadcast(Intent(ACTION_STATE).setPackage(packageName).putExtra("state", "ready"))
        } catch (_: Exception) {
            sendBroadcast(Intent(ACTION_STATE).setPackage(packageName).putExtra("state", "error"))
            stopSelf()
        }
    }

    private fun extractModel(destination: File) {
        val staging = File(filesDir, "vosk-model-staging")
        staging.deleteRecursively()
        staging.mkdirs()
        assets.open(MODEL_ASSET).use { raw -> ZipInputStream(raw).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                val name = entry.name.replace('\\', '/')
                require(!name.startsWith("/") && name.split('/').none { it == ".." }) { "Invalid model archive" }
                val out = File(staging, name)
                if (entry.isDirectory) out.mkdirs() else {
                    out.parentFile?.mkdirs()
                    FileOutputStream(out).use { file -> zip.copyTo(file) }
                }
                zip.closeEntry()
            }
        } }
        val unpacked = File(staging, "vosk-model-small-pl-0.22")
        require(unpacked.isDirectory) { "Expected Polish model folder is missing" }
        if (destination.exists()) destination.deleteRecursively()
        check(unpacked.renameTo(destination)) { "Unable to install local speech model" }
        File(destination, ".emoaitab-ready").writeText("0.22")
        staging.deleteRecursively()
    }

    override fun onPartialResult(hypothesis: String?) {
        val phrase = text(hypothesis)
        if (containsWake(phrase)) activateWake()
    }

    override fun onResult(hypothesis: String?) = handleRecognized(text(hypothesis))
    override fun onFinalResult(hypothesis: String?) = handleRecognized(text(hypothesis))
    override fun onTimeout() = Unit

    private fun handleRecognized(phrase: String) {
        if (phrase.isBlank() || questionPending) return
        val wakeAt = phrase.indexOfWake()
        if (wakeAt >= 0) {
            activateWake()
            val afterWake = phrase.substring(wakeAt + WAKE_WORD.length).trim(' ', ',', '.', '!', '?', ':', ';')
            if (afterWake.isBlank()) return
            deliverQuestion(afterWake)
            return
        }
        if (awaitingQuestion && SystemClock.elapsedRealtime() <= wakeWindowUntil) deliverQuestion(phrase)
    }

    private fun activateWake() {
        wakeWindowUntil = SystemClock.elapsedRealtime() + WAKE_WINDOW_MS
        awaitingQuestion = true
        sendBroadcast(Intent(ACTION_STATE).setPackage(packageName).putExtra("state", "wake"))
    }

    private fun deliverQuestion(question: String) {
        awaitingQuestion = false
        questionPending = true
        speech?.setPause(true)
        sendBroadcast(Intent(ACTION_QUESTION).setPackage(packageName).putExtra("text", question.take(1000)))
    }

    private fun text(json: String?): String = runCatching {
        JSONObject(json ?: "{}").let { it.optString("text").ifBlank { it.optString("partial") } }
    }.getOrDefault("")
        .lowercase(java.util.Locale.forLanguageTag("pl-PL")).replace(Regex("[^\\p{L}\\p{N} ]"), " ").replace(Regex("\\s+"), " ").trim()

    private fun containsWake(phrase: String): Boolean = phrase.indexOfWake() >= 0
    private fun String.indexOfWake(): Int = Regex("(?<![\\p{L}\\p{N}])iskra(?![\\p{L}\\p{N}])").find(this)?.range?.first ?: -1

    private val resumeReceiver = object : android.content.BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == ACTION_PAUSE) speech?.setPause(true)
            else {
                questionPending = false
                wakeWindowUntil = 0L
                awaitingQuestion = false
                speech?.setPause(false)
                speech?.reset()
            }
        }
    }

    override fun onError(exception: Exception?) {
        sendBroadcast(Intent(ACTION_STATE).setPackage(packageName).putExtra("state", "error"))
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(resumeReceiver) }
        speech?.stop()
        speech?.shutdown()
        recognizer?.close()
        model?.close()
        worker.shutdownNow()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "pl.emoaitab.app.voice.START"
        const val ACTION_STATE = "pl.emoaitab.app.voice.STATE"
        const val ACTION_QUESTION = "pl.emoaitab.app.voice.QUESTION"
        const val ACTION_RESUME = "pl.emoaitab.app.voice.RESUME"
        const val ACTION_PAUSE = "pl.emoaitab.app.voice.PAUSE"
        private const val CHANNEL_ID = "emoaitab-wakeword"
        private const val NOTIFICATION_ID = 4211
        private const val MODEL_ASSET = "vosk-model-small-pl-0.22.zip"
        private const val SAMPLE_RATE = 16000.0f
        private const val WAKE_WORD = "iskra"
        private const val WAKE_WINDOW_MS = 12_000L
    }
}
