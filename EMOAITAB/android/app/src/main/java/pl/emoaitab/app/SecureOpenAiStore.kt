package pl.emoaitab.app

import android.content.Context

class SecureOpenAiStore(context: Context) {
    private val encrypted = SecureDeviceStore(context, "emoaitab-openai")
    fun load(): String? = encrypted.load()?.deviceToken
    fun save(key: String) {
        require(key.startsWith("sk-") && key.length in 24..512 && key.none { it.isWhitespace() })
        encrypted.save("https://api.openai.com", key)
    }
    fun clear() = encrypted.clear()
}
