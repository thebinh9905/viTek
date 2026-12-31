package io.github.thebinh9905.vitek.smart

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.GeneralSecurityException
import java.security.KeyStore
import java.security.ProviderException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Encrypts the API key at rest. An interface so JVM tests can run without AndroidKeyStore. */
interface SecretBox {
    fun seal(plain: String): String
    fun open(sealed: String): String?
}

/** AES-256-GCM with a non-exportable key held by Android Keystore. */
class KeystoreSecretBox : SecretBox {
    private fun key(): SecretKey {
        val store = KeyStore.getInstance(PROVIDER).apply { load(null) }
        (store.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, PROVIDER).run {
            init(
                KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build()
            )
            generateKey()
        }
    }

    override fun seal(plain: String): String {
        val cipher = Cipher.getInstance(TRANSFORM).apply { init(Cipher.ENCRYPT_MODE, key()) }
        val body = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        return encode(cipher.iv) + ":" + encode(body)
    }

    override fun open(sealed: String): String? = try {
        val (iv, body) = sealed.split(':', limit = 2).map { Base64.decode(it, Base64.NO_WRAP) }
        val cipher = Cipher.getInstance(TRANSFORM)
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, iv))
        String(cipher.doFinal(body), Charsets.UTF_8)
    } catch (_: GeneralSecurityException) {
        null
    } catch (_: ProviderException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    } catch (_: IndexOutOfBoundsException) {
        null
    }

    private fun encode(b: ByteArray) = Base64.encodeToString(b, Base64.NO_WRAP)

    private companion object {
        const val PROVIDER = "AndroidKeyStore"
        const val ALIAS = "vitek_gemini_key"
        const val TRANSFORM = "AES/GCM/NoPadding"
    }
}

/** Where a request goes. */
enum class GeminiRoute {
    /** Google's Gemini app, with the account and plan the user is signed in to there. */
    APP,

    /** The Gemini API with the user's own key; the answer appears in the keyboard. */
    KEY
}

/** Gemini is off until the user turns it on. */
class GeminiSettings(context: Context, private val box: SecretBox = KeystoreSecretBox()) {
    private val prefs = context.getSharedPreferences("vitek_gemini_v1", Context.MODE_PRIVATE)

    var enabled: Boolean
        get() = prefs.getBoolean("enabled", false)
        set(value) = prefs.edit().putBoolean("enabled", value).apply()

    var route: GeminiRoute
        get() = GeminiRoute.entries.find { it.name == prefs.getString("route", null) }
            ?: if (hasKey) GeminiRoute.KEY else GeminiRoute.APP
        set(value) = prefs.edit().putString("route", value.name).apply()

    var model: String
        get() = prefs.getString("model", null)?.takeIf { it in MODELS } ?: MODEL_FLASH
        set(value) = prefs.edit().putString("model", value).apply()

    /** Cheap, unlike [apiKey], which asks Android Keystore to decrypt and must stay off the main thread. */
    val hasKey: Boolean get() = prefs.contains("api_key")

    var apiKey: String?
        get() = prefs.getString("api_key", null)?.let(box::open)
        set(value) {
            // Pasted keys often carry spaces or line breaks, which are illegal in a header.
            val clean = value.orEmpty().filter { it in '!'..'~' }
            prefs.edit().apply {
                if (clean.isEmpty()) remove("api_key") else putString("api_key", box.seal(clean))
            }.apply()
        }

    companion object {
        const val MODEL_FLASH = "gemini-3.8-flash"
        const val MODEL_FLASH_LITE = "gemini-3.5-flash-lite"
        val MODELS = listOf(MODEL_FLASH, MODEL_FLASH_LITE)
    }
}
