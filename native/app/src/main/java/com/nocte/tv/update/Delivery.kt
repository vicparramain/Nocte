package com.nocte.tv.update

import com.nocte.tv.setup.KeyKind
import org.json.JSONObject
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * What whoever looks after a friend's TV sends it from home (native/tools/deliver.py): the keys it lacks and Trakt's sign-in,
 * in one file beside Nocte's releases that this TV alone opens. Both ends know one thing nobody else does, the TMDb key
 * already on the TV ([secret]): the file's name ([name]) and the key it is sealed with both come of it, so the public
 * repository shows neither what a file holds nor whose it is.
 *
 * The file: [MAGIC], a salt (16 bytes), a nonce (12), then a JSON object under AES-256-GCM, its key HKDF-SHA256 of the secret
 * and the salt, with everything before the nonce authenticated too. deliver.py pads the object, so its length says nothing.
 * Pure (DeliveryTest, and deliver.py's own tests, over one file made by both).
 */
object Delivery {
    /** The release that carries the files: a pre-release, which GitHub never gives as the latest. */
    const val RELEASE = "deliveries"
    private const val MAGIC = "NOCTE1"
    private const val SALT = 16
    private const val NONCE = 12
    private const val TAG_BITS = 128
    private const val HMAC = "HmacSHA256"
    private val HEX_KEY = Regex("[0-9a-fA-F]{32}")

    /** What a file brings: [made] (epoch seconds) tells a newer one; [trakt] is Trakt's answer to the sign-in, with its user. */
    class Sent(val made: Long, val keys: Map<KeyKind, String>, val user: String, val password: String, val trakt: JSONObject?,
               val sync: Boolean) {
        override fun toString(): String = "Sent(${keys.size} keys, account ${user.isNotEmpty()}, trakt ${trakt != null})"
    }

    /** The secret both ends share: the TMDb key on this TV, null without one of its form. */
    fun secret(tmdbKey: String?): ByteArray? {
        val key = KeyKind.clean(tmdbKey.orEmpty())
        if (!KeyKind.TMDB.fits(key)) return null
        return (if (HEX_KEY.matches(key)) key.lowercase() else key).toByteArray(Charsets.UTF_8)
    }

    /** The name of this TV's file. */
    fun name(secret: ByteArray): String =
        "delivery-" + Updater.hex(hmac("nocte delivery name 1".toByteArray(), secret)).take(32) + ".bin"

    /** What [file] brings; null when it is not sealed with [secret], or is nothing of Nocte's. */
    fun open(secret: ByteArray, file: ByteArray): Sent? {
        val magic = MAGIC.toByteArray()
        val head = magic.size + SALT
        if (file.size <= head + NONCE + TAG_BITS / 8 || !file.copyOf(magic.size).contentEquals(magic)) return null
        val sealing = hmac(hmac(file.copyOfRange(magic.size, head), secret), "nocte delivery key 1".toByteArray() + 1.toByte())
        val text = runCatching {
            Cipher.getInstance("AES/GCM/NoPadding").run {
                init(Cipher.DECRYPT_MODE, SecretKeySpec(sealing, "AES"), GCMParameterSpec(TAG_BITS, file, head, NONCE))
                updateAAD(file, 0, head)
                String(doFinal(file, head + NONCE, file.size - head - NONCE), Charsets.UTF_8)
            }
        }.getOrNull() ?: return null
        val json = runCatching { JSONObject(text) }.getOrNull() ?: return null
        val keys = json.optJSONObject("keys") ?: JSONObject()
        return Sent(
            made = json.optLong("made"),
            // TMDb's is never in it: it is what opens the file
            keys = (KeyKind.entries - KeyKind.TMDB).associateWith { KeyKind.clean(keys.optString(it.field)) }
                .filter { (kind, value) -> kind.fits(value) },
            user = json.optString("user").trim(), password = json.optString("password"),
            trakt = json.optJSONObject("trakt")?.takeIf { it.optString("access_token").isNotEmpty() },
            sync = json.optBoolean("sync"))
    }

    private fun hmac(key: ByteArray, words: ByteArray): ByteArray =
        Mac.getInstance(HMAC).run { init(SecretKeySpec(key, HMAC)); doFinal(words) }
}
