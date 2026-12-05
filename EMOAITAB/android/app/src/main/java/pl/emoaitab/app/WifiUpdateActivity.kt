package pl.emoaitab.app

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import android.widget.*
import java.net.Inet4Address
import java.io.File

class WifiUpdateActivity : Activity() {
    private var server: WifiUpdateServer? = null
    private lateinit var status: TextView
    private lateinit var install: Button
    private var verified = false
    private var awaitingPermission = false
    private var generation = 0
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(32,32,32,32); setBackgroundColor(Color.rgb(16,24,32)) }
        content.addView(TextView(this).apply { text = "ISKRA · Aktualizacja przez Wi-Fi"; textSize=26f; setTextColor(Color.WHITE) })
        status = TextView(this).apply { textSize=20f; setTextColor(Color.WHITE); setPadding(0,24,0,24); contentDescription="wifi-update-status" }
        content.addView(status)
        content.addView(Button(this).apply { text="Włącz odbiór przez Wi-Fi (10 minut)"; setOnClickListener { startServer() } })
        install = Button(this).apply { text="Zainstaluj sprawdzoną aktualizację"; isEnabled=false; setOnClickListener { installApk() } }
        content.addView(install)
        content.addView(TextView(this).apply { text="Na innym komputerze w tej samej sieci otwórz podany adres w przeglądarce. Prześlij APK podpisany tym samym kluczem co zainstalowana ISKRA. Klucz OpenAI i ustawienia pozostaną na tablecie. Zamknięcie tego ekranu wyłącza odbiór."; textSize=16f; setTextColor(Color.LTGRAY) })
        content.addView(Button(this).apply { text="Wróć do ISKRY"; setOnClickListener { finish() } })
        setContentView(ScrollView(this).apply { addView(content) })
        startServer()
    }
    private fun startServer() {
        val current = ++generation
        server?.close(); server=null; verified=false; install.isEnabled=false
        val connectivity=getSystemService(ConnectivityManager::class.java)
        val network=connectivity.allNetworks.firstOrNull { connectivity.getNetworkCapabilities(it)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)==true }
        val address=network?.let { connectivity.getLinkProperties(it)?.linkAddresses?.map { it.address }?.filterIsInstance<Inet4Address>()?.firstOrNull { !it.isLoopbackAddress } }
        if (address==null) { status.text="Połącz tablet z Wi-Fi i włącz odbiór ponownie."; return }
        runCatching {
            WifiUpdateServer(applicationContext,address,{ message -> runOnUiThread { if(current == generation && !isDestroyed && !verified) status.text=message } },{ message ->
                runOnUiThread { if(current == generation && !isDestroyed) { verified=true; install.isEnabled=true; status.text="APK gotowy do instalacji.\n$message" } }
            })
        }.onSuccess {
            server=it
            status.text="Adres: ${it.url}\nKod: ${it.code}\nSesja trwa 10 minut."
            it.start()
        }.onFailure { status.text="Nie udało się otworzyć odbioru Wi-Fi. Spróbuj ponownie." }
    }
    private fun installApk() {
        if (!verified) return
        install.isEnabled=false
        val file=File(cacheDir,"wifi-update/verified.apk")
        Thread {
            val valid=runCatching { WifiUpdateServer.validateApk(this,file) }.isSuccess
            runOnUiThread {
                if (!isDestroyed) {
                    if (valid) { install.isEnabled=true; launchInstaller() }
                    else { status.text="APK nie przeszedł ponownego sprawdzenia."; verified=false }
                }
            }
        }.start()
    }
    private fun launchInstaller() {
        if (!packageManager.canRequestPackageInstalls()) {
            awaitingPermission=true
            startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:$packageName")))
            return
        }
        val uri=Uri.parse("content://$packageName.updates/update.apk")
        startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri,"application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION).putExtra(Intent.EXTRA_NOT_UNKNOWN_SOURCE,true))
    }
    override fun onResume() {
        super.onResume()
        if (awaitingPermission) {
            awaitingPermission=false
            if(packageManager.canRequestPackageInstalls()) installApk()
            else status.text="Instalacja wymaga zgody Androida. APK pozostaje gotowy; możesz spróbować ponownie."
        }
    }
    override fun onStop() { generation++; server?.close(); server=null; if(!verified) status.text="Odbiór wyłączony. Włącz nową sesję, aby uzyskać adres i kod."; super.onStop() }
    override fun onDestroy() { server?.close(); super.onDestroy() }
}
