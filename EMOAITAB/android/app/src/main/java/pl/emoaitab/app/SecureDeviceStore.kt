package pl.emoaitab.app

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONObject
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Stores only the private service URL and device token; the OpenAI API key never reaches disk. */
class SecureDeviceStore(context: Context, storeName: String = "emoaitab-device") {
    private val preferences = context.getSharedPreferences(storeName, Context.MODE_PRIVATE)

    @Synchronized fun save(endpoint: String, deviceToken: String) {
        require(endpoint.startsWith("https://")) { "Service endpoint must use HTTPS" }
        require(deviceToken.isNotBlank() && deviceToken.length <= 512)
        val payload = JSONObject().put("endpoint", endpoint).put("deviceToken", deviceToken).toString().toByteArray(Charsets.UTF_8)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        val combined = cipher.iv + cipher.doFinal(payload)
        check(preferences.edit().putString(KEY, Base64.encodeToString(combined, Base64.NO_WRAP)).commit()) { "Could not save device pairing" }
    }

    @Synchronized fun load(): Pairing? = runCatching {
        val encoded = preferences.getString(KEY, null) ?: return null
        val combined = Base64.decode(encoded, Base64.NO_WRAP)
        require(combined.size > IV_LENGTH)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(TAG_BITS, combined.copyOfRange(0, IV_LENGTH)))
        val json = JSONObject(String(cipher.doFinal(combined.copyOfRange(IV_LENGTH, combined.size)), Charsets.UTF_8))
        Pairing(json.getString("endpoint"), json.getString("deviceToken"))
    }.getOrNull()

    @Synchronized fun clear() {
        preferences.edit().remove(KEY).commit()
    }

    private fun secretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        (keyStore.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }

    data class Pairing(val endpoint: String, val deviceToken: String)

    private companion object {
        const val KEYSTORE = "AndroidKeyStore"
        const val ALIAS = "pl.emoaitab.device-token.v1"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_LENGTH = 12
        const val TAG_BITS = 128
        const val KEY = "pairing"
    }
}
