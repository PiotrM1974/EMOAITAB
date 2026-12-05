package pl.emoaitab.app

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlertDialog
import android.app.Activity
import android.graphics.Color
import android.graphics.ImageFormat
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.net.Uri
import android.os.Handler
import android.os.HandlerThread
import android.os.Bundle
import android.content.pm.PackageManager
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
import java.io.IOException
import java.net.URL
import java.util.concurrent.Executors
import javax.net.ssl.HttpsURLConnection

class MainActivity : Activity() {
    private lateinit var webView: WebView
    private val networkExecutor = Executors.newSingleThreadExecutor()
    private val appHost = "appassets.androidplatform.net"
    private val assetPrefix = "/assets/iskra/"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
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
        webView.loadUrl("https://$appHost/assets/iskra/index.html")
    }

    override fun onBackPressed() {
        if (this::webView.isInitialized && webView.canGoBack()) webView.goBack() else super.onBackPressed()
    }

    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: android.content.Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == SETTINGS_REQUEST && resultCode == RESULT_OK && this::webView.isInitialized) {
            webView.evaluateJavascript("window.iskraApiConfigured=true;document.getElementById('api-key-status').textContent='Połączono z prywatną usługą EMOAITAB.';window.onEmoAiConfigured?.();", null)
        }
    }

    @Deprecated("Deprecated in Android API 33")
    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == CAMERA_REQUEST) {
            if (grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) captureObjectOnce()
            else deliverAiResult(false, null)
        }
    }

    override fun onDestroy() {
        networkExecutor.shutdownNow()
        if (this::webView.isInitialized) webView.destroy()
        super.onDestroy()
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
        @JavascriptInterface fun isPaired(): Boolean = SecureDeviceStore(applicationContext).load() != null

        @JavascriptInterface fun sendText(text: String) {
            if (text.isBlank() || text.length > 1000) return
            networkExecutor.execute {
                val result = runCatching { askService(text) }.fold(
                    onSuccess = { it.put("ok", true) },
                    onFailure = { JSONObject().put("ok", false).put("error", "ai_unavailable") }
                )
                runOnUiThread {
                    if (this@MainActivity::webView.isInitialized) webView.evaluateJavascript("window.onEmoAiResponse?.(${result})", null)
                }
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
    }

    private fun isTrustedAppPage(): Boolean =
        webView.url?.startsWith("https://$appHost$assetPrefix") == true

    private fun askService(text: String, imageDataUrl: String? = null): JSONObject {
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
        val payload = JSONObject().put("purpose", if (imageDataUrl == null) "typed_question" else "object_question").put("text", text.trim())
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
        val payload = (result ?: JSONObject()).put("ok", ok)
        runOnUiThread {
            if (this::webView.isInitialized) webView.evaluateJavascript("window.onEmoAiResponse?.(${payload})", null)
        }
    }

    private fun askAboutObject(jpegBase64: String) {
        networkExecutor.execute {
            val result = runCatching { askService("Opisz krótko przedmiot widoczny na zdjęciu. Jeśli nie da się go rozpoznać, powiedz to wprost.", "data:image/jpeg;base64,$jpegBase64") }
            deliverAiResult(result.isSuccess, result.getOrNull())
        }
    }

    @SuppressLint("MissingPermission")
    private fun captureObjectOnce() {
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.CAMERA), CAMERA_REQUEST)
            return
        }
        val thread = HandlerThread("emoaitab-object-camera").apply { start() }
        val handler = Handler(thread.looper)
        try {
            val manager = getSystemService(CAMERA_SERVICE) as CameraManager
            val ids = manager.cameraIdList
            val cameraId = ids.firstOrNull { id ->
                manager.getCameraCharacteristics(id).get(android.hardware.camera2.CameraCharacteristics.LENS_FACING) ==
                    android.hardware.camera2.CameraCharacteristics.LENS_FACING_FRONT
            } ?: ids.first()
            val characteristics = manager.getCameraCharacteristics(cameraId)
            val sizes = characteristics.get(android.hardware.camera2.CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
                ?.getOutputSizes(ImageFormat.JPEG)?.toList().orEmpty()
            val size = sizes.filter { it.width <= 1280 && it.height <= 720 }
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
            }
            reader.setOnImageAvailableListener({ source ->
                val image = source.acquireLatestImage() ?: return@setOnImageAvailableListener
                val bytes = try {
                    val buffer = image.planes[0].buffer
                    ByteArray(buffer.remaining()).also { buffer.get(it) }
                } finally { image.close() }
                cleanup()
                askAboutObject(Base64.encodeToString(bytes, Base64.NO_WRAP))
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
                                    deliverAiResult(false, null)
                                }
                            }, handler)
                        }
                        override fun onConfigureFailed(s: CameraCaptureSession) {
                            cleanup()
                            deliverAiResult(false, null)
                        }
                    }, handler)
                }
                override fun onDisconnected(device: CameraDevice) { camera = device; cleanup(); deliverAiResult(false, null) }
                override fun onError(device: CameraDevice, error: Int) { camera = device; cleanup(); deliverAiResult(false, null) }
            }, handler)
        } catch (_: Exception) {
            thread.quitSafely()
            deliverAiResult(false, null)
        }
    }

    private companion object {
        const val SETTINGS_REQUEST = 1001
        const val CAMERA_REQUEST = 1002
    }
}

