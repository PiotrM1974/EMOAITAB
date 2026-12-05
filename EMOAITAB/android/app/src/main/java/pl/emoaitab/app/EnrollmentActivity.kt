package pl.emoaitab.app

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.SurfaceTexture
import android.hardware.camera2.*
import android.os.*
import android.view.*
import android.widget.*

/** Local face enrollment with a manual shutter and explicit camera selection. */
class EnrollmentActivity : Activity(), TextureView.SurfaceTextureListener {
    private lateinit var preview: TextureView
    private lateinit var shutter: Button
    private lateinit var status: TextView
    private var camera: CameraDevice? = null
    private var session: CameraCaptureSession? = null
    private var surface: Surface? = null
    private val handler = Handler(Looper.getMainLooper())
    private var name = ""
    private var taking = false
    private var active = false
    private var opening = false
    private var front = false
    private lateinit var cameraChoice: Button
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        name = intent.getStringExtra("name").orEmpty().trim()
        front = intent.getBooleanExtra("front", false)
        if (!name.matches(Regex("[\\p{L}\\p{N}][\\p{L}\\p{N} .'-]{0,79}"))) { finish(); return }
        ConversationFace.end(this)
        sendBroadcast(Intent(IskraVoiceService.ACTION_PAUSE).setPackage(packageName))
        active = true
        val layout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(16,16,16,16) }
        status = TextView(this).apply { text = instructions(); textSize = 20f }
        layout.addView(status)
        cameraChoice = Button(this).apply {
            text = "Zmień kamerę (obecnie: ${if (front) "przednia" else "tylna"})"
            setOnClickListener {
                if (!taking && !opening) {
                    closePreview(); front = !front; shutter.isEnabled = false
                    text = "Zmień kamerę (obecnie: ${if (front) "przednia" else "tylna"})"
                    status.text = instructions()
                    handler.postDelayed({ openPreview() }, 500)
                }
            }
        }
        layout.addView(cameraChoice)
        preview = TextureView(this).apply { surfaceTextureListener = this@EnrollmentActivity }
        layout.addView(preview, LinearLayout.LayoutParams(-1, 0, 1f))
        shutter = Button(this).apply { text = "Zrób zdjęcie"; isEnabled = false; setOnClickListener { takePhoto() } }
        layout.addView(shutter)
        layout.addView(Button(this).apply { text = "Anuluj i wróć do ISKRY"; setOnClickListener { finish() } })
        setContentView(layout)
        stopService(Intent(this, DoorPresenceService::class.java))
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) requestPermissions(arrayOf(Manifest.permission.CAMERA), 1)
    }
    override fun onRequestPermissionsResult(code: Int, permissions: Array<out String>, results: IntArray) {
        super.onRequestPermissionsResult(code, permissions, results)
        if (results.firstOrNull() == PackageManager.PERMISSION_GRANTED && preview.isAvailable) openPreview()
        else status.text = "Brak zgody na kamerę. Włącz ją w ustawieniach aplikacji i spróbuj ponownie."
    }
    @android.annotation.SuppressLint("MissingPermission")
    private fun openPreview() {
        if (!active || taking || opening || camera != null || checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) return
        opening = true
        val manager = getSystemService(CameraManager::class.java)
        try {
            val facing = if (front) CameraCharacteristics.LENS_FACING_FRONT else CameraCharacteristics.LENS_FACING_BACK
            val id = manager.cameraIdList.firstOrNull { manager.getCameraCharacteristics(it).get(CameraCharacteristics.LENS_FACING) == facing } ?: error("Requested camera unavailable")
            preview.surfaceTexture?.setDefaultBufferSize(640, 480)
            configurePreviewTransform()
            surface = Surface(preview.surfaceTexture)
            manager.openCamera(id, object : CameraDevice.StateCallback() {
                override fun onOpened(device: CameraDevice) {
                    opening = false
                    if (!active || taking) { device.close(); return }
                    camera = device
                    device.createCaptureSession(listOf(surface!!), object : CameraCaptureSession.StateCallback() {
                        override fun onConfigured(s: CameraCaptureSession) {
                            if (!active || taking) { s.close(); return }
                            session = s
                            runCatching { s.setRepeatingRequest(device.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW).apply { addTarget(surface!!) }.build(), null, handler) }
                                .onSuccess { shutter.isEnabled = true }.onFailure { status.text = "Nie udało się uruchomić podglądu." }
                        }
                        override fun onConfigureFailed(s: CameraCaptureSession) { s.close(); status.text = "Błąd podglądu kamery." }
                    }, handler)
                }
                override fun onDisconnected(device: CameraDevice) { opening = false; device.close(); camera = null; shutter.isEnabled = false }
                override fun onError(device: CameraDevice, error: Int) { opening = false; device.close(); camera = null; status.text = "Wybrana kamera jest niedostępna. Spróbuj ponownie." }
            }, handler)
        } catch (_: Exception) { opening = false; status.text = "Nie udało się uruchomić wybranej kamery." }
    }
    private fun instructions() = "Wzorzec: $name · kamera ${if (front) "przednia" else "tylna"}. Ustaw jedną, dobrze oświetloną twarz na wprost. Zdjęcie zostanie przetworzone tylko lokalnie."
    private fun configurePreviewTransform() {
        if (preview.width == 0 || preview.height == 0) return
        val rotation = windowManager.defaultDisplay.rotation
        val view = android.graphics.RectF(0f, 0f, preview.width.toFloat(), preview.height.toFloat())
        val matrix = android.graphics.Matrix()
        if (rotation == Surface.ROTATION_90 || rotation == Surface.ROTATION_270) {
            val buffer = android.graphics.RectF(0f, 0f, 480f, 640f)
            buffer.offset(view.centerX() - buffer.centerX(), view.centerY() - buffer.centerY())
            matrix.setRectToRect(view, buffer, android.graphics.Matrix.ScaleToFit.FILL)
            val scale = maxOf(preview.height / 480f, preview.width / 640f)
            matrix.postScale(scale, scale, view.centerX(), view.centerY())
            matrix.postRotate(90f * (rotation - 2), view.centerX(), view.centerY())
        } else {
            val scale = maxOf(preview.width / 480f, preview.height / 640f)
            matrix.setScale(480f * scale / preview.width, 640f * scale / preview.height, view.centerX(), view.centerY())
            if (rotation == Surface.ROTATION_180) matrix.postRotate(180f, view.centerX(), view.centerY())
        }
        preview.setTransform(matrix)
    }
    private fun closePreview() { runCatching { session?.close() }; session = null; runCatching { camera?.close() }; camera = null; surface?.release(); surface = null }
    private fun takePhoto() {
        if (taking) return
        taking = true; shutter.isEnabled = false; cameraChoice.isEnabled = false; status.text = "Robię zdjęcie…"; closePreview()
        val rotation = when (windowManager.defaultDisplay.rotation) { Surface.ROTATION_90 -> 90; Surface.ROTATION_180 -> 180; Surface.ROTATION_270 -> 270; else -> 0 }
        val app = applicationContext
        worker.execute {
            val image = runCatching { Thread.sleep(400); if (front) FrontCameraCapture.capture(app, rotation) else FrontCameraCapture.captureRearForEnrollment(app, rotation) }
            handler.post { finish() }
            val result = runCatching {
                val bytes = android.util.Base64.decode(image.getOrThrow().substringAfter("base64,"), android.util.Base64.NO_WRAP)
                val bitmap = android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: error("Nieczytelne zdjęcie")
                try {
                    LocalFaceEngine(app).use { engine ->
                        val faces = engine.detect(bitmap)
                        require(faces.size == 1 && faces[0].confidence >= 0.9f && faces[0].width >= 70f) { "Potrzebne jedno wyraźne ujęcie twarzy. Spróbuj ponownie." }
                        val vector = engine.embedding(bitmap, faces[0])
                        EntryPresenceStore(app).use { store ->
                            val matches = store.people.filter { it.displayName.equals(name, true) }
                            require(matches.size <= 1) { "Kilka osób ma to samo imię. Użyj innej nazwy." }
                            store.savePerson(matches.firstOrNull()?.personId ?: java.util.UUID.randomUUID().toString().replace("-", ""), name, vector)
                        }
                    }
                } finally { bitmap.recycle(); bytes.fill(0) }
            }
            handler.post {
                android.util.Log.i("IskraTiming", "enrollment_complete success=${result.isSuccess} front=$front")
                Toast.makeText(app, if (result.isSuccess) "Profil $name zapisany lokalnie." else "Nie zapisano profilu. Ustaw jedną twarz na wprost i spróbuj ponownie.", Toast.LENGTH_LONG).show()

            }
        }
    }
    override fun onSurfaceTextureAvailable(texture: SurfaceTexture, width: Int, height: Int) { handler.postDelayed({ openPreview() }, 500) }
    override fun onSurfaceTextureSizeChanged(texture: SurfaceTexture, width: Int, height: Int) { configurePreviewTransform() }
    override fun onSurfaceTextureUpdated(texture: SurfaceTexture) = Unit
    override fun onSurfaceTextureDestroyed(texture: SurfaceTexture): Boolean { closePreview(); return true }
    override fun onResume() { super.onResume(); active = true; if (::preview.isInitialized && preview.isAvailable && !taking) handler.postDelayed({ openPreview() }, 500) }
    override fun onStop() { active = false; closePreview(); super.onStop() }
    override fun onDestroy() {
        active = false; closePreview()

        sendBroadcast(Intent(IskraVoiceService.ACTION_RESUME).setPackage(packageName))
        super.onDestroy()
    }
    companion object { private val worker = java.util.concurrent.Executors.newSingleThreadExecutor() }
}
