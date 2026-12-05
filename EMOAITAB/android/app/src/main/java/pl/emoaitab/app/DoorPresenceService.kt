package pl.emoaitab.app

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.media.Image
import android.media.ImageReader
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.SystemClock
import android.util.Range
import android.view.Surface
import java.io.ByteArrayOutputStream
import java.util.UUID
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.hypot

/** Door-facing camera pipeline. Frames and bitmaps are transient and stay on-device. */
class DoorPresenceService : Service() {
    private val inference = Executors.newSingleThreadExecutor()
    private val processing = AtomicBoolean(false)
    private val classifier = DoorCrossingClassifier()
    private val tracks = linkedMapOf<String, Track>()
    private var engine: LocalFaceEngine? = null
    private var store: EntryPresenceStore? = null
    private var cameraThread: HandlerThread? = null
    private var cameraHandler: Handler? = null
    private var camera: CameraDevice? = null
    private var session: CameraCaptureSession? = null
    private var reader: ImageReader? = null
    private var lastFrameAt = 0L
    @Volatile private var closed = false
    private var opening = false
    private var cachedPeople = emptyList<EntryPresenceStore.PersonProfile>()
    private var profilesLoadedAt = 0L
    @Volatile private var analyzedFrames = 0L
    @Volatile private var lastAnalysisMs = 0L
    private var candidateId: String? = null
    private var candidateFrames = 0

    override fun onCreate() {
        super.onCreate()
        startForegroundCompat()
        store = EntryPresenceStore(applicationContext)
        cameraThread = HandlerThread("emoaitab-door-camera").apply { start() }
        cameraHandler = Handler(cameraThread!!.looper)
        inference.execute {
            android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND)
            try {
                val people = store?.people.orEmpty().filter { it.embedding != null }
                if (people.isEmpty()) { stopSelf(); return@execute }
                engine = LocalFaceEngine(applicationContext)
                cameraHandler?.post { if (!closed) runCatching { openDoorCamera() }.onFailure { opening = false; stopSelf() } }
            } catch (_: Exception) { stopSelf() }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY
    override fun onBind(intent: Intent?): IBinder? = null

    private fun startForegroundCompat() {
        val manager = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Lokalne rozpoznawanie przy wejściu", NotificationManager.IMPORTANCE_LOW)
        )
        val notification = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, CHANNEL_ID) else {
            @Suppress("DEPRECATION") Notification.Builder(this)
        }.setSmallIcon(android.R.drawable.ic_menu_camera)
            .setContentTitle("EMOAITAB obserwuje wejście lokalnie")
            .setContentText("Obraz nie opuszcza tabletu")
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= 29) startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA)
        else startForeground(NOTIFICATION_ID, notification)
    }

    private fun openDoorCamera() {
        if (closed) return
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) { stopSelf(); return }
        val manager = getSystemService(CAMERA_SERVICE) as CameraManager
        val cameraId = manager.cameraIdList.firstOrNull { id ->
            manager.getCameraCharacteristics(id).get(android.hardware.camera2.CameraCharacteristics.LENS_FACING) ==
                android.hardware.camera2.CameraCharacteristics.LENS_FACING_FRONT
        } ?: run { stopSelf(); return }
        val characteristics = manager.getCameraCharacteristics(cameraId)
        val sizes = characteristics.get(android.hardware.camera2.CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
            ?.getOutputSizes(android.graphics.ImageFormat.YUV_420_888)?.toList().orEmpty()
        val size = sizes.filter { it.width <= 1280 && it.height <= 720 }
            .maxByOrNull { it.width * it.height } ?: sizes.minByOrNull { it.width * it.height } ?: run { stopSelf(); return }
        val output = ImageReader.newInstance(size.width, size.height, android.graphics.ImageFormat.YUV_420_888, 3)
        reader = output
        output.setOnImageAvailableListener({ source ->
            if (closed) return@setOnImageAvailableListener
            val now = SystemClock.elapsedRealtime()
            if (now - lastFrameAt < FRAME_INTERVAL_MS || !processing.compareAndSet(false, true)) {
                source.acquireLatestImage()?.close()
                return@setOnImageAvailableListener
            }
            val image = source.acquireLatestImage()
            if (image == null) { processing.set(false); return@setOnImageAvailableListener }
            lastFrameAt = now
            val frame = try { copyYuv(image) } finally { image.close() }
            try { inference.execute {
                val start = SystemClock.elapsedRealtime()
                try { if (!closed) { processFrame(frame); analyzedFrames++ } }
                catch (_: Exception) { if (!closed) android.util.Log.w("IskraPresence", "Frame analysis failed") }
                finally { lastAnalysisMs = SystemClock.elapsedRealtime() - start; processing.set(false) }
            } } catch (_: java.util.concurrent.RejectedExecutionException) { processing.set(false) }
        }, cameraHandler)

        opening = true
        manager.openCamera(cameraId, object : CameraDevice.StateCallback() {
            override fun onOpened(device: CameraDevice) {
                opening = false
                if (closed) { device.close(); cameraThread?.quitSafely(); return }
                camera = device
                device.createCaptureSession(listOf(output.surface), object : CameraCaptureSession.StateCallback() {
                    override fun onConfigured(configured: CameraCaptureSession) {
                        if (closed) { configured.close(); return }
                        session = configured
                        val request = device.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW).apply {
                            addTarget(output.surface)
                            set(CaptureRequest.CONTROL_MODE, CaptureRequest.CONTROL_MODE_AUTO)
                            val ranges = characteristics.get(android.hardware.camera2.CameraCharacteristics.CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES).orEmpty()
                            ranges.filter { it.lower <= 15 && it.upper <= 20 }.maxByOrNull { it.upper }?.let {
                                set(CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE, Range(it.lower, it.upper))
                            }
                        }.build()
                        configured.setRepeatingRequest(request, null, cameraHandler)
                    }
                    override fun onConfigureFailed(session: CameraCaptureSession) { stopSelf() }
                }, cameraHandler)
            }
            override fun onDisconnected(device: CameraDevice) { opening = false; device.close(); if(closed) cameraThread?.quitSafely() else stopSelf() }
            override fun onError(device: CameraDevice, error: Int) { opening = false; device.close(); if(closed) cameraThread?.quitSafely() else stopSelf() }
        }, cameraHandler)
    }

    private fun processFrame(frame: YuvFrame) {
        val bitmap = frame.toBitmap()
        try {
            if (SystemClock.elapsedRealtime() - profilesLoadedAt > 5000 || profilesLoadedAt == 0L) {
                cachedPeople = store?.people.orEmpty().filter { it.embedding != null }
                profilesLoadedAt = SystemClock.elapsedRealtime()
            }
            val people = cachedPeople
            val active = mutableSetOf<String>()
            val faces = engine?.detect(bitmap).orEmpty()
            var visibleId: String? = null
            var visibleName = ""
            for (face in faces) {
                if (face.width < 21f) continue
                val vector = engine?.embedding(bitmap, face) ?: continue
                val ranked = people.mapNotNull { person ->
                    val profile = person.embedding ?: return@mapNotNull null
                    val score = cosine(vector, profile)
                    person to score
                }.sortedByDescending { it.second }
                val best = ranked.firstOrNull() ?: continue
                if (best.second < MATCH_THRESHOLD) continue
                if (ranked.size > 1 && best.second - ranked[1].second < 0.08) continue
                val match = best.first
                if (faces.size == 1) { visibleId = match.personId; visibleName = match.displayName }
                val centerX = (face.x + face.width / 2) / bitmap.width
                val centerY = (face.y + face.height / 2) / bitmap.height
                val track = findTrack(match.personId, centerX, centerY) ?: Track(UUID.randomUUID().toString(), match.personId, centerX, centerY, SystemClock.elapsedRealtime()).also {
                    tracks[it.id] = it
                }
                track.x = centerX
                track.y = centerY
                track.lastSeenMs = SystemClock.elapsedRealtime()
                active += track.id
                val signedDoorDistance = centerY - DOOR_LINE_Y
                val crossing = classifier.observe(track.id, signedDoorDistance.toDouble(), face.confidence.toDouble(), track.lastSeenMs)
                if (crossing != null) recordCrossing(match.personId, match.displayName, crossing)
            }
            if (visibleId != null && visibleId == candidateId) candidateFrames++ else { candidateId = visibleId; candidateFrames = if (visibleId == null) 0 else 1 }
            sendBroadcast(Intent(ACTION_PERSON_VISIBLE).setPackage(packageName)
                .putExtra("personId", if (candidateFrames >= 3) visibleId else "")
                .putExtra("displayName", if (candidateFrames >= 3) visibleName else ""))
            val expired = tracks.values.filter { SystemClock.elapsedRealtime() - it.lastSeenMs > TRACK_TTL_MS }.map { it.id }
            expired.forEach { id -> classifier.forgetTrack(id); tracks.remove(id) }
        } finally { bitmap.recycle() }
    }

    private fun findTrack(personId: String, x: Float, y: Float): Track? = tracks.values
        .asSequence().filter { it.personId == personId && SystemClock.elapsedRealtime() - it.lastSeenMs <= TRACK_TTL_MS }
        .minByOrNull { hypot((it.x - x).toDouble(), (it.y - y).toDouble()) }
        ?.takeIf { hypot((it.x - x).toDouble(), (it.y - y).toDouble()) < TRACK_DISTANCE }

    private fun recordCrossing(personId: String, displayName: String, crossing: DoorCrossingClassifier.Direction) {
        val direction = if (crossing == DoorCrossingClassifier.Direction.INBOUND) EntryTransition.Direction.INBOUND else EntryTransition.Direction.OUTBOUND
        val eventId = UUID.randomUUID().toString().replace("-", "")
        val result = runCatching { store?.recordTransition(personId, eventId, direction, true, System.currentTimeMillis()) }.getOrNull() ?: return
        if (!result.greet || !store?.claimGreeting(eventId).orFalse()) return
        sendBroadcast(Intent(ACTION_PERSON_ENTERED).setPackage(packageName)
            .putExtra("eventId", eventId).putExtra("personId", personId).putExtra("displayName", displayName))
    }

    private fun Boolean?.orFalse() = this == true
    private fun cosine(a: FloatArray, b: FloatArray): Float {
        if (a.size != b.size || a.isEmpty()) return -1f
        var value = 0.0
        for (i in a.indices) value += a[i] * b[i]
        return value.toFloat()
    }

    private fun copyYuv(image: Image): YuvFrame {
        fun plane(index: Int): ByteArray {
            val buffer = image.planes[index].buffer.duplicate()
            return ByteArray(buffer.remaining()).also(buffer::get)
        }
        val planes = image.planes
        return YuvFrame(image.width, image.height, plane(0), plane(1), plane(2),
            planes[0].rowStride, planes[1].rowStride, planes[2].rowStride,
            planes[0].pixelStride, planes[1].pixelStride, planes[2].pixelStride)
    }

    private data class YuvFrame(
        val width: Int, val height: Int, val y: ByteArray, val u: ByteArray, val v: ByteArray,
        val yRow: Int, val uRow: Int, val vRow: Int, val yPixel: Int, val uPixel: Int, val vPixel: Int
    ) {
        fun toBitmap(): Bitmap {
            val targetWidth = minOf(width, 640)
            val targetHeight = (height * targetWidth / width).coerceAtLeast(1)
            val pixels = IntArray(targetWidth * targetHeight)
            for (targetRow in 0 until targetHeight) for (targetColumn in 0 until targetWidth) {
                val row = targetRow * height / targetHeight
                val column = targetColumn * width / targetWidth
                val yy = (y[row * yRow + column * yPixel].toInt() and 0xff) - 16
                val uv = (row / 2)
                val uu = (u[uv * uRow + (column / 2) * uPixel].toInt() and 0xff) - 128
                val vv = (v[uv * vRow + (column / 2) * vPixel].toInt() and 0xff) - 128
                val luma = (if (yy < 0) 0 else yy) * 1192
                val red = (luma + 1634 * vv).coerceIn(0, 262143)
                val green = (luma - 833 * vv - 400 * uu).coerceIn(0, 262143)
                val blue = (luma + 2066 * uu).coerceIn(0, 262143)
                pixels[targetRow * targetWidth + targetColumn] = Color.rgb((red shr 10).coerceIn(0, 255), (green shr 10).coerceIn(0, 255), (blue shr 10).coerceIn(0, 255))
            }
            return Bitmap.createBitmap(pixels, targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
        }
    }

    private data class Track(val id: String, val personId: String, var x: Float, var y: Float, var lastSeenMs: Long)

    override fun onDestroy() {
        closed = true
        cameraHandler?.post {
            runCatching { session?.close() }; runCatching { camera?.close() }; runCatching { reader?.close() }
            if (!opening) cameraThread?.quitSafely()
        }
        // Drain the single analysis worker before releasing its native ONNX sessions.
        inference.execute { runCatching { engine?.close() }; runCatching { store?.close() } }
        inference.shutdown()
        super.onDestroy()
    }

    override fun dump(fd: java.io.FileDescriptor, writer: java.io.PrintWriter, args: Array<out String>?) {
        writer.println("closed=$closed processing=${processing.get()} analyzedFrames=$analyzedFrames lastAnalysisMs=$lastAnalysisMs")
    }

    companion object {
        const val ACTION_START = "pl.emoaitab.app.presence.START"
        const val ACTION_PERSON_ENTERED = "pl.emoaitab.app.presence.ENTRY"
        const val ACTION_PERSON_VISIBLE = "pl.emoaitab.app.presence.VISIBLE"
        private const val CHANNEL_ID = "emoaitab-door-presence"
        private const val NOTIFICATION_ID = 4212
        private const val FRAME_INTERVAL_MS = 250L
        private const val TRACK_TTL_MS = 2500L
        private const val TRACK_DISTANCE = 0.24
        private const val DOOR_LINE_Y = 0.62f
        private const val MATCH_THRESHOLD = 0.42f
    }
}
