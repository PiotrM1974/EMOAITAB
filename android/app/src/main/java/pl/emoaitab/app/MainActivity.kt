package pl.emoaitab.app

import android.app.Activity
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.view.WindowManager
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.webkit.JavascriptInterface

class MainActivity : Activity() {
    private lateinit var webView: WebView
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
            webView.evaluateJavascript("document.getElementById('api-key-status').textContent='Połączono z prywatną usługą EMOAITAB.';", null)
        }
    }

    override fun onDestroy() {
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

        @JavascriptInterface fun openSettings() {
            runOnUiThread {
                if (!isTrustedAppPage()) return@runOnUiThread
                startActivityForResult(android.content.Intent(this@MainActivity, SettingsActivity::class.java), SETTINGS_REQUEST)
            }
        }
    }

    private fun isTrustedAppPage(): Boolean =
        webView.url?.startsWith("https://$appHost$assetPrefix") == true

    private companion object {
        const val SETTINGS_REQUEST = 1001
    }
}
