package pl.emoaitab.app

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.*
import java.io.File

/** Private native display for a recipe or a photo captured by ISKRA. */
class ContentActivity : Activity() {
    private val handler = Handler(Looper.getMainLooper())
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        val layout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(24,24,24,24); setBackgroundColor(Color.BLACK) }
        layout.addView(Button(this).apply { text = "Wróć do ISKRY"; setOnClickListener { returnToFace() } })
        val photo = intent.getStringExtra("photo")
        if (photo != null && photo.matches(Regex("[a-f0-9-]{36}"))) {
            val file = File(filesDir, "photos/$photo.jpg")
            if (file.exists()) layout.addView(ImageView(this).apply { setImageURI(android.net.Uri.fromFile(file)); adjustViewBounds = true; scaleType = ImageView.ScaleType.FIT_CENTER }, LinearLayout.LayoutParams(-1, 0, 1f))
            handler.postDelayed({ returnToFace() }, 10000)
        } else {
            val text = TextView(this).apply { text = intent.getStringExtra("body").orEmpty().take(12000); textSize = 23f; setTextColor(Color.WHITE); setTextIsSelectable(true) }
            layout.addView(ScrollView(this).apply { addView(text) }, LinearLayout.LayoutParams(-1, 0, 1f))
        }
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContentView(layout)
    }
    override fun onResume() { super.onResume(); visible = true }
    private fun returnToFace() {
        startActivity(android.content.Intent(this, MainActivity::class.java).addFlags(android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP or android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP))
        finish()
    }
    override fun onPause() { visible = false; super.onPause() }
    override fun onDestroy() { handler.removeCallbacksAndMessages(null); super.onDestroy() }
    companion object { @Volatile var visible = false }
}
