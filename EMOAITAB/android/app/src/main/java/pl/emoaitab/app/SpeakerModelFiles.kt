package pl.emoaitab.app

import android.content.Context
import java.io.File
import java.util.zip.ZipInputStream

object SpeakerModelFiles {
    @Synchronized fun prepare(context: Context): File {
        val directory = File(context.filesDir, "vosk-model-spk-0.4")
        if (File(directory, ".ready").isFile) return directory
        context.assets.open("vosk-model-spk-0.4.zip").use { raw -> ZipInputStream(raw).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                require(entry.name.startsWith("vosk-model-spk-0.4/") && !entry.name.split('/').contains("..") && !entry.name.contains('\\'))
                val file = File(context.filesDir, entry.name)
                if (entry.isDirectory) file.mkdirs() else { file.parentFile?.mkdirs(); file.outputStream().use { zip.copyTo(it) } }
                zip.closeEntry()
            }
        } }
        check(File(directory, "final.ext.raw").isFile)
        File(directory, ".ready").writeText("0.4")
        return directory
    }
}
