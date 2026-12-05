package pl.emoaitab.app

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.ImageFormat
import android.hardware.camera2.*
import android.media.ImageReader
import android.os.Handler
import android.os.HandlerThread
import android.util.Base64
import java.io.IOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** One front JPEG in memory. All Camera2 state and cleanup stay on one handler. */
object FrontCameraCapture {
    // Keep callbacks alive even when Android completes openCamera after a timeout.
    private val cameraThread by lazy { HandlerThread("iskra-front-tool").apply { start() } }
    @SuppressLint("MissingPermission")
    fun capture(context: Context, rotationDegrees: Int): String = captureFacing(context, rotationDegrees, CameraCharacteristics.LENS_FACING_FRONT)
    fun captureRearForEnrollment(context: Context, rotationDegrees: Int): String = captureFacing(context, rotationDegrees, CameraCharacteristics.LENS_FACING_BACK)
    @Synchronized
    @SuppressLint("MissingPermission")
    private fun captureFacing(context: Context, rotationDegrees: Int, facing: Int): String {
        if (context.checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED)
            throw IOException("camera_permission_missing_open_settings")
        val manager = context.getSystemService(CameraManager::class.java)
        val id = manager.cameraIdList.firstOrNull {
            manager.getCameraCharacteristics(it).get(CameraCharacteristics.LENS_FACING) == facing
        } ?: throw IOException("requested_camera_unavailable")
        val info = manager.getCameraCharacteristics(id)
        val sizes = info.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)?.getOutputSizes(ImageFormat.JPEG).orEmpty()
        val size = sizes.filter { it.width <= 1920 && it.height <= 1080 }.maxByOrNull { it.width * it.height }
            ?: sizes.minByOrNull { it.width * it.height } ?: throw IOException("camera_jpeg_unavailable")
        val handler = Handler(cameraThread.looper)
        val done = CountDownLatch(1)
        var jpeg: ByteArray? = null
        var failure = "camera_failed"
        var finished = false
        var device: CameraDevice? = null
        var session: CameraCaptureSession? = null
        var reader: ImageReader? = null
        fun finish(error: String? = null) {
            if (finished) return
            finished = true
            if (error != null) failure = error
            runCatching { session?.close() }; runCatching { device?.close() }; runCatching { reader?.close() }
            done.countDown()
        }
        handler.post {
            try {
                val imageReader = ImageReader.newInstance(size.width, size.height, ImageFormat.JPEG, 2)
                reader = imageReader
                imageReader.setOnImageAvailableListener({ source ->
                    if (!finished) {
                        try {
                            source.acquireLatestImage()?.use { image ->
                                val buffer = image.planes[0].buffer
                                jpeg = ByteArray(buffer.remaining()).also { buffer.get(it) }
                            }
                            finish(if (jpeg == null) "camera_empty_frame" else null)
                        } catch (_: Exception) { finish("camera_frame_failed") }
                    }
                }, handler)
                manager.openCamera(id, object : CameraDevice.StateCallback() {
                    override fun onOpened(camera: CameraDevice) {
                        if (finished) { camera.close(); return }
                        device = camera
                        try {
                            camera.createCaptureSession(listOf(imageReader.surface), object : CameraCaptureSession.StateCallback() {
                                override fun onConfigured(configured: CameraCaptureSession) {
                                    if (finished) { configured.close(); return }
                                    session = configured
                                    try {
                                        val request = camera.createCaptureRequest(CameraDevice.TEMPLATE_STILL_CAPTURE).apply {
                                            addTarget(imageReader.surface)
                                            set(CaptureRequest.JPEG_ORIENTATION, if (facing == CameraCharacteristics.LENS_FACING_BACK) 0 else ((info.get(CameraCharacteristics.SENSOR_ORIENTATION) ?: 0) + rotationDegrees) % 360)
                                            set(CaptureRequest.JPEG_QUALITY, 65.toByte())
                                        }.build()
                                        configured.capture(request, object : CameraCaptureSession.CaptureCallback() {
                                            override fun onCaptureFailed(s: CameraCaptureSession, r: CaptureRequest, f: CaptureFailure) { finish("camera_capture_failed") }
                                        }, handler)
                                    } catch (_: Exception) { finish("camera_capture_failed") }
                                }
                                override fun onConfigureFailed(s: CameraCaptureSession) { s.close(); finish("camera_configuration_failed") }
                            }, handler)
                        } catch (_: Exception) { finish("camera_session_failed") }
                    }
                    override fun onDisconnected(camera: CameraDevice) { camera.close(); finish("camera_disconnected") }
                    override fun onError(camera: CameraDevice, error: Int) { camera.close(); finish("camera_busy_or_unavailable") }
                }, handler)
                handler.postDelayed({ finish("camera_timeout") }, 10000)
            } catch (_: Exception) { finish("camera_open_failed") }
        }
        try {
            if (!done.await(12, TimeUnit.SECONDS)) throw IOException("camera_timeout")
            val bytes = jpeg ?: throw IOException(failure)
            if (facing == CameraCharacteristics.LENS_FACING_BACK) {
                val bitmap = android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: throw IOException("bad_jpeg")
                val degrees = ((info.get(CameraCharacteristics.SENSOR_ORIENTATION) ?: 0) - rotationDegrees + 360) % 360
                val rotated = android.graphics.Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, android.graphics.Matrix().apply { postRotate(degrees.toFloat()) }, true)
                val output = java.io.ByteArrayOutputStream(); rotated.compress(android.graphics.Bitmap.CompressFormat.JPEG, 85, output)
                if (rotated !== bitmap) rotated.recycle(); bitmap.recycle()
                return "data:image/jpeg;base64," + Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP)
            }
            return "data:image/jpeg;base64," + Base64.encodeToString(bytes, Base64.NO_WRAP)
        } finally {
            handler.post { finish("camera_cancelled") }
        }
    }
}
