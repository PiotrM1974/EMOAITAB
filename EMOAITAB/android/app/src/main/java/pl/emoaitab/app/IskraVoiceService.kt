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
    private var speakerModel: org.vosk.SpeakerModel? = null
    private var voiceEnrollmentId: String? = null
    private val voiceSamples = mutableListOf<FloatArray>()
    private var enrollmentListening = false
    private var latestSpeaker: EntryPresenceStore.PersonProfile? = null
    private var recognizer: Recognizer? = null
    private var speech: SpeechService? = null
    private var wakeWindowUntil = 0L
    private var awaitingQuestion = false
    private var questionPending = false
    private val followUp = FollowUpWindow()
    private val main = android.os.Handler(android.os.Looper.getMainLooper())

    override fun onCreate() {
        super.onCreate()
        startForegroundCompat()
        val controlFilter = android.content.IntentFilter().apply { addAction(ACTION_RESUME); addAction(ACTION_PAUSE); addAction(ACTION_ENROLL_VOICE); addAction(ACTION_ENROLL_NEXT); addAction(ACTION_ENROLL_CANCEL) }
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
            val spk = runCatching { org.vosk.SpeakerModel(SpeakerModelFiles.prepare(this).absolutePath) }.getOrNull()
            speakerModel = spk
            speakerReady = spk != null
            android.util.Log.i("IskraVoice", "Speaker model ready: ${spk != null}")
            val loadedRecognizer = if (spk != null) Recognizer(loadedModel, SAMPLE_RATE, spk) else Recognizer(loadedModel, SAMPLE_RATE)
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
        if (voiceEnrollmentId != null) {
            if (FollowUpWindow.isStop(phrase)) finishVoiceEnrollment("cancelled")
            return
        }
        if (questionPending) return
        if (FollowUpWindow.isStop(phrase) && (awaitingQuestion || followUp.active(SystemClock.elapsedRealtime()))) { stopConversation(); return }
        if (phrase.isNotBlank()) followUp.beginSpeech(SystemClock.elapsedRealtime())
        if (containsWake(phrase)) activateWake()
    }

    override fun onResult(hypothesis: String?) = handleResult(hypothesis)
    override fun onFinalResult(hypothesis: String?) = handleResult(hypothesis)
    override fun onTimeout() = Unit

    private fun handleResult(json: String?) {
        val result = runCatching { JSONObject(json ?: "{}") }.getOrDefault(JSONObject())
        val vector = result.optJSONArray("spk")?.let { values -> if(values.length() == 128) FloatArray(128) { values.optDouble(it).toFloat() } else null }
        val frames = result.optInt("spk_frames", 0)
        if (voiceEnrollmentId != null) {
            if (FollowUpWindow.isStop(text(json))) { finishVoiceEnrollment("cancelled"); return }
            if (!enrollmentListening) return
            val words = text(json).split(' ').filter { it.isNotBlank() }.toSet()
            val expected = VoiceEnrollmentActivity.SENTENCES[voiceSamples.size.coerceAtMost(4)].lowercase(java.util.Locale.forLanguageTag("pl-PL")).replace(Regex("[^\\p{L} ]"), "").split(' ').toSet()
            val clear = vector != null && frames >= 200 && words.intersect(expected).size >= maxOf(5, expected.size / 2) && vector.all { it.isFinite() }
            if (!clear || (voiceSamples.isNotEmpty() && VoiceMatchPolicy.cosine(voiceSamples[0], vector!!) < 0.60)) {
                if (words.isNotEmpty()) voiceProgress("retry")
                return
            }
            voiceSamples.add(vector!!)
            if (voiceSamples.size == 5) {
                val id = voiceEnrollmentId!!
                val average = FloatArray(128) { i -> voiceSamples.sumOf { it[i].toDouble() }.div(5).toFloat() }
                val saved = runCatching { EntryPresenceStore(this).use { it.saveVoice(id, average) } }.isSuccess
                finishVoiceEnrollment(if(saved) "done" else "error")
            } else voiceProgress("sample_saved") // Keep recording through all five sentences.
            return
        }
        latestSpeaker = null
        if (vector != null && frames >= 150) runCatching {
            EntryPresenceStore(this).use { store ->
                val ranked = store.voiceProfiles.map { it to VoiceMatchPolicy.cosine(vector, it.embedding) }.sortedByDescending { it.second }
                if (ranked.isNotEmpty() && VoiceMatchPolicy.confident(ranked[0].second, ranked.getOrNull(1)?.second ?: -1.0)) latestSpeaker = ranked[0].first
            }
        }
        handleRecognized(text(json))
    }

    private fun voiceProgress(status: String) {
        sendBroadcast(Intent(ACTION_ENROLL_PROGRESS).setPackage(packageName).putExtra("status", status).putExtra("count", voiceSamples.size))
    }
    private fun finishVoiceEnrollment(status: String) {
        voiceProgress(status)
        voiceEnrollmentId = null; voiceSamples.clear(); enrollmentListening = false; questionPending = false; stopConversation()
        speech?.reset(); speech?.setPause(false)
    }

    private fun handleRecognized(phrase: String) {
        if (phrase.isBlank() || questionPending) return
        if (FollowUpWindow.isStop(phrase) && (awaitingQuestion || followUp.active(SystemClock.elapsedRealtime()) || containsWake(phrase))) { stopConversation(); return }
        val wakeAt = phrase.indexOfWake()
        if (wakeAt >= 0) {
            activateWake()
            val afterWake = phrase.substring(wakeAt + WAKE_WORD.length).trim(' ', ',', '.', '!', '?', ':', ';')
            if (afterWake.isBlank()) return
            deliverQuestion(afterWake)
            return
        }
        if (awaitingQuestion && SystemClock.elapsedRealtime() <= wakeWindowUntil) deliverQuestion(phrase)
        else if (followUp.accept(phrase, SystemClock.elapsedRealtime()) == 1) deliverQuestion(phrase)
    }

    private fun stopConversation() {
        followUp.close(); awaitingQuestion = false; wakeWindowUntil = 0L
        sendBroadcast(Intent(ACTION_STATE).setPackage(packageName).putExtra("state", "ready"))
    }

    private fun activateWake() {
        wakeWindowUntil = SystemClock.elapsedRealtime() + WAKE_WINDOW_MS
        awaitingQuestion = true
        main.postDelayed({ if (awaitingQuestion && !questionPending && SystemClock.elapsedRealtime() >= wakeWindowUntil) stopConversation() }, WAKE_WINDOW_MS + 100)
        sendBroadcast(Intent(ACTION_STATE).setPackage(packageName).putExtra("state", "wake"))
    }

    private fun deliverQuestion(question: String) {
        VoiceIdentity.set(latestSpeaker?.personId, latestSpeaker?.displayName)
        followUp.close()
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
            if (intent?.action == ACTION_ENROLL_VOICE) {
                val id = intent.getStringExtra("personId") ?: return
                if (speakerModel == null || recognizer == null || EntryPresenceStore(this@IskraVoiceService).use { store -> store.people.none { it.personId == id } }) { voiceProgress("error"); return }
                voiceEnrollmentId = id; voiceSamples.clear()
                enrollmentListening = true
                followUp.close(); awaitingQuestion = false; questionPending = false
                speech?.reset(); speech?.setPause(false)
            } else if (intent?.action == ACTION_ENROLL_NEXT) {
                if (voiceEnrollmentId != null) { enrollmentListening = true; speech?.reset(); speech?.setPause(false) }
            } else if (intent?.action == ACTION_ENROLL_CANCEL) {
                if (voiceEnrollmentId != null) finishVoiceEnrollment("cancelled")
            } else if (intent?.action == ACTION_PAUSE) { followUp.close(); speech?.setPause(true) }
            else {
                if (voiceEnrollmentId != null) return
                questionPending = false
                wakeWindowUntil = 0L
                awaitingQuestion = false
                speech?.setPause(false)
                speech?.reset()
                if (intent?.getBooleanExtra("followup", false) == true) {
                    followUp.open(SystemClock.elapsedRealtime())
                    sendBroadcast(Intent(ACTION_STATE).setPackage(packageName).putExtra("state", "followup"))
                    main.postDelayed(object : Runnable {
                        override fun run() {
                            if (questionPending || awaitingQuestion) return
                            if (followUp.active(SystemClock.elapsedRealtime())) main.postDelayed(this, 250)
                            else sendBroadcast(Intent(ACTION_STATE).setPackage(packageName).putExtra("state", "ready"))
                        }
                    }, 10000)
                } else { followUp.close(); sendBroadcast(Intent(ACTION_STATE).setPackage(packageName).putExtra("state", "ready")) }
            }
        }
    }

    override fun onError(exception: Exception?) {
        sendBroadcast(Intent(ACTION_STATE).setPackage(packageName).putExtra("state", "error"))
    }

    override fun dump(fd: java.io.FileDescriptor, writer: java.io.PrintWriter, args: Array<out String>?) {
        writer.println("recognizerReady=${recognizer != null} speakerReady=$speakerReady questionPending=$questionPending awaitingQuestion=$awaitingQuestion followUp=${followUp.active(SystemClock.elapsedRealtime())} enrollmentActive=${voiceEnrollmentId != null} enrollmentListening=$enrollmentListening")
    }

    override fun onDestroy() {
        ConversationFace.end(this)
        speakerReady = false
        main.removeCallbacksAndMessages(null)
        runCatching { unregisterReceiver(resumeReceiver) }
        speech?.stop()
        speech?.shutdown()
        recognizer?.close()
        speakerModel?.close()
        model?.close()
        worker.shutdownNow()
        super.onDestroy()
    }

    companion object {
        @Volatile var speakerReady = false
        const val ACTION_START = "pl.emoaitab.app.voice.START"
        const val ACTION_STATE = "pl.emoaitab.app.voice.STATE"
        const val ACTION_QUESTION = "pl.emoaitab.app.voice.QUESTION"
        const val ACTION_RESUME = "pl.emoaitab.app.voice.RESUME"
        const val ACTION_PAUSE = "pl.emoaitab.app.voice.PAUSE"
        const val ACTION_ENROLL_VOICE = "pl.emoaitab.app.voice.ENROLL"
        const val ACTION_ENROLL_NEXT = "pl.emoaitab.app.voice.ENROLL_NEXT"
        const val ACTION_ENROLL_CANCEL = "pl.emoaitab.app.voice.ENROLL_CANCEL"
        const val ACTION_ENROLL_PROGRESS = "pl.emoaitab.app.voice.ENROLL_PROGRESS"
        private const val CHANNEL_ID = "emoaitab-wakeword"
        private const val NOTIFICATION_ID = 4211
        private const val MODEL_ASSET = "vosk-model-small-pl-0.22.zip"
        private const val SAMPLE_RATE = 16000.0f
        private const val WAKE_WORD = "iskra"
        private const val WAKE_WINDOW_MS = 12_000L
    }
}
