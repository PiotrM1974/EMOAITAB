package pl.emoaitab.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.graphics.BitmapFactory
import java.io.File

/** User-selected external photo only; no broad gallery permission. */
class PhotoPickerActivity : Activity() {
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        if (state == null) startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE), 1)
    }
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        val uri = data?.data
        if (resultCode != RESULT_OK || uri == null) { finish(); return }
        Thread {
            val id = runCatching {
                val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                contentResolver.openInputStream(uri).use { BitmapFactory.decodeStream(it, null, options) }
                require(options.outWidth > 0 && options.outHeight > 0)
                options.inSampleSize = 1
                while (maxOf(options.outWidth, options.outHeight) / options.inSampleSize > 1920) options.inSampleSize *= 2
                options.inJustDecodeBounds = false
                val bitmap = contentResolver.openInputStream(uri).use { BitmapFactory.decodeStream(it, null, options) } ?: error("Invalid image")
                val photoId = java.util.UUID.randomUUID().toString()
                val file = File(filesDir, "photos/$photoId.jpg"); file.parentFile?.mkdirs()
                try { file.outputStream().use { bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 85, it) } } finally { bitmap.recycle() }
                photoId
            }.getOrNull()
            runOnUiThread {
                if (id != null) startActivity(Intent(this, ContentActivity::class.java).putExtra("photo", id))
                else android.widget.Toast.makeText(this, "Nie udało się otworzyć zdjęcia.", android.widget.Toast.LENGTH_LONG).show()
                finish()
            }
        }.start()
    }
}
