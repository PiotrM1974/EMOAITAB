package pl.emoaitab.app

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent

/** Local playback supervision; never clicks subscriptions, links, or paid controls. */
object YouTubePlayback {
    private val main = Handler(Looper.getMainLooper())
    @Volatile var active = false; private set
    @Volatile var paused = false; private set
    private var generation = 0
    @Volatile var skippedAds = 0; private set
    fun media(context: Context, key: Int) {
        val audio = context.getSystemService(AudioManager::class.java)
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, key))
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, key))
    }
    fun begin(context: Context) {
        active = true; paused = true
        media(context, KeyEvent.KEYCODE_MEDIA_PAUSE)
        val expected = ++generation
        var endSamples = 0
        val watcher = object : Runnable {
            override fun run() {
                if (!active || expected != generation) return
                val service = TabletAccessibilityService.current
                val state = runCatching { service?.youtubeState() }.getOrNull()
                if (state?.optBoolean("visible") == true) {
                    if (!paused && runCatching { service?.youtubeControl("skip_ad") == true }.getOrDefault(false)) skippedAds++
                    val ended = YouTubePolicy.finished(state.optBoolean("ad"), state.optBoolean("replay"), paused, state.optDouble("position", -1.0).toFloat(), state.optDouble("maximum", -1.0).toFloat())
                    endSamples = if (ended) endSamples + 1 else 0
                    if (endSamples >= 1) { close(context); return }
                } else endSamples = 0
                main.postDelayed(this, 1000)
            }
        }
        main.post(watcher)
    }
    fun resume(context: Context) {
        val service = TabletAccessibilityService.current ?: return
        if (!service.youtubeState().optBoolean("fullscreen") || service.youtubeState().optBoolean("minimized")) { pause(context); return }
        if (!active) begin(context)
        paused = false; media(context, KeyEvent.KEYCODE_MEDIA_PLAY)
        service.youtubeControl("autoplay_off")
    }
    fun onWake(context: Context) {
        val service = TabletAccessibilityService.current ?: return
        if (!service.youtubeState().optBoolean("player")) return
        if (!active) begin(context)
        paused = true; media(context, KeyEvent.KEYCODE_MEDIA_PAUSE)
        showFace(service)
    }
    fun pause(context: Context) { paused = true; media(context, KeyEvent.KEYCODE_MEDIA_PAUSE) }
    fun close(context: Context) {
        media(context, KeyEvent.KEYCODE_MEDIA_PAUSE)
        active = false; paused = true; generation++
        TabletAccessibilityService.current?.let { service ->
            // Exit fullscreen, collapse the watch page, then dismiss YouTube's own miniplayer.
            // Never send Back to an unrelated application.
            fun dismiss(attempt: Int) {
                val state = service.youtubeState()
                if (!state.optBoolean("player")) { showFace(service); return }
                if (state.optBoolean("minimized")) {
                    service.youtubeControl("close_miniplayer")
                    main.postDelayed({ showFace(service) }, 350)
                } else if (attempt < 3) {
                    service.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK)
                    main.postDelayed({ dismiss(attempt + 1) }, 500)
                } else showFace(service)
            }
            dismiss(0)
        }
    }
    private fun showFace(service: TabletAccessibilityService) {
        service.startActivity(Intent(service, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NO_USER_ACTION or Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP))
    }
}
