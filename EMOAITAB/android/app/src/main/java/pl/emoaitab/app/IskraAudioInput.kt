package pl.emoaitab.app

import android.media.*
import android.media.audiofx.*
import android.os.Handler
import android.os.Looper
import org.vosk.Recognizer
import org.vosk.android.RecognitionListener
import java.util.concurrent.atomic.AtomicBoolean

/** Owns one microphone and local PCM; recognizer lifetime is owned by IskraVoiceService. */
class IskraAudioInput(private val recognizer: Recognizer) {
    private val main = Handler(Looper.getMainLooper())
    private val recorder = AudioRecord.Builder().setAudioSource(MediaRecorder.AudioSource.VOICE_RECOGNITION)
        .setAudioFormat(AudioFormat.Builder().setSampleRate(16000).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_IN_MONO).build())
        .setBufferSizeInBytes(maxOf(6400, AudioRecord.getMinBufferSize(16000, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)*2)).build()
    private val audio = CommandAudioBuffer(16000*30)
    private val ns = runCatching { NoiseSuppressor.create(recorder.audioSessionId)?.apply { enabled = true } }.getOrNull()
    private val aec = runCatching { AcousticEchoCanceler.create(recorder.audioSessionId)?.apply { enabled = true } }.getOrNull()
    @Volatile private var running = false
    @Volatile private var paused = false
    private val resetRequested = AtomicBoolean(false)
    private var thread: Thread? = null
    @Volatile var rmsDb = -120.0; private set
    @Volatile var clippedPercent = 0.0; private set
    val noiseSuppression get() = ns?.enabled == true
    val echoCancellation get() = aec?.enabled == true
    fun openAfter(seconds: Double) { if (seconds.isFinite() && seconds >= 0) audio.openAfter(kotlin.math.ceil(seconds*16000).toLong()) else audio.close() }
    fun openNow() = audio.openNow()
    fun closeGate() = audio.close()
    fun takeCommand(): ByteArray? = audio.take()
    fun reset() { resetRequested.set(true) }
    fun setPause(value: Boolean) { paused = value; if (value) audio.close() }
    fun startListening(listener: RecognitionListener) {
        check(recorder.state == AudioRecord.STATE_INITIALIZED)
        running = true
        thread = Thread({
            android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_AUDIO)
            val buffer = ShortArray(1600)
            try {
                recorder.startRecording()
                while (running) {
                    val count = recorder.read(buffer, 0, buffer.size)
                    if (count < 0) error("Audio read failed")
                    if (!running || count == 0) continue
                    if (paused) continue
                    if (resetRequested.getAndSet(false)) recognizer.reset()
                    audio.append(buffer, count)
                    var sum = 0.0; var clipped = 0
                    for (i in 0 until count) { val v = buffer[i].toInt(); sum += v.toDouble()*v; if (kotlin.math.abs(v) >= 32700) clipped++ }
                    rmsDb = 20*kotlin.math.log10((kotlin.math.sqrt(sum/count)/32768).coerceAtLeast(0.000001))
                    clippedPercent = 100.0*clipped/count
                    if (recognizer.acceptWaveForm(buffer, count)) {
                        val result = recognizer.result
                        main.post { if (running && !paused) listener.onResult(result) }
                    } else {
                        val result = recognizer.partialResult
                        main.post { if (running && !paused) listener.onPartialResult(result) }
                    }
                }
            } catch (error: Exception) { if (running) main.post { listener.onError(error) } }
            finally { buffer.fill(0); audio.close() }
        }, "iskra-audio-input").apply { start() }
    }
    fun stop() {
        running = false; audio.close(); runCatching { recorder.stop() }
        thread?.join(3000)
        check(thread?.isAlive != true) { "Audio worker did not stop" }
        main.removeCallbacksAndMessages(null)
    }
    fun shutdown() { stop(); ns?.release(); aec?.release(); recorder.release() }
}
