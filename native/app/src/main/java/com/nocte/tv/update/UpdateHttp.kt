package com.nocte.tv.update

import com.nocte.tv.Out
import com.nocte.tv.jellyfin.Guard
import com.nocte.tv.sonos.Lan
import okhttp3.CookieJar
import okhttp3.Dns
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Response
import java.io.IOException
import java.net.InetAddress
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

/**
 * What the updater may ask, and of whom ([verdict]): GitHub's API for the latest release and its files, by GET alone, as
 * nobody (no credentials, no cookie), by HTTPS on GitHub's own hosts (api.github.com; github.com's release downloads and
 * the githubusercontent.com hosts they redirect to). Plain http only to the computer's fake release server, which the dev
 * provider names on a debug build or the emulator alone ([fake], [FakeName]), within the home network
 * ([Guard.HomeNetworkOnly]). Before each request and on each hop of a redirect. Pure ([verdict], UpdaterTest).
 */
class UpdateGuard(private val fake: HttpUrl?) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val why = verdict(request.method, request.url, request.headers.names(), fake)
        if (why != null) {
            Out.w("updates: refused a request ($why)")
            throw IOException("Nocte's updater never asks this: $why")
        }
        return chain.proceed(request)
    }

    companion object {
        const val API = "https://api.github.com"
        private val HOSTS = setOf("api.github.com", "github.com")
        private const val CONTENT = ".githubusercontent.com"
        private val CREDENTIALS = setOf("authorization", "proxy-authorization", "cookie")

        /** Null when the request may go; else why not. */
        fun verdict(method: String, url: HttpUrl, headers: Set<String>, fake: HttpUrl?): String? = when {
            method != "GET" -> "it only reads, by GET ($method)"
            url.username.isNotEmpty() || url.password.isNotEmpty() || headers.any { it.lowercase() in CREDENTIALS } ->
                "it asks as nobody"
            fake != null && url.host == fake.host && url.port == fake.port -> null
            !url.isHttps -> "GitHub by https alone"
            url.host in HOSTS || url.host.endsWith(CONTENT) -> null
            else -> "GitHub's hosts alone"
        }

        /**
         * The updater's client: the app's connections and threads, the [UpdateGuard] and the home network's fence; with
         * a [fake] server, its name turned back into its address ([FakeName]).
         */
        fun client(base: OkHttpClient, fake: HttpUrl?): OkHttpClient = base.newBuilder()
            .apply {
                interceptors().clear()
                networkInterceptors().clear()
            }
            .addInterceptor(UpdateGuard(fake))
            .addNetworkInterceptor(UpdateGuard(fake))
            .addNetworkInterceptor(Guard.HomeNetworkOnly)
            .cookieJar(CookieJar.NO_COOKIES)
            .followSslRedirects(false)
            .readTimeout(60, TimeUnit.SECONDS)
            .apply { if (fake != null) dns(FakeName.Lookup) }
            .build()
    }
}

/**
 * The computer's fake release server, for the emulator's tests: the dev provider gives its address (http://10.0.2.2:8765,
 * the computer as the emulator sees it), which the updater asks by a name made of it ("10-0-2-2.update.invalid"), as the
 * soundbar's are made (sonos/SpeakerName), for when Android's network security config let plain http reach listed names
 * alone (res/xml/network_security_config.xml), and RFC 6761 keeps them from resolving anywhere: [Lookup] turns one back into its
 * private address itself. Pure but [Lookup] (UpdaterTest).
 */
object FakeName {
    const val DOMAIN = "update.invalid"

    /** The fake server's base as the updater asks it, from the address the computer gave; null unless http to a private address. */
    fun base(given: String): HttpUrl? {
        val url = given.trim().toHttpUrlOrNull() ?: return null
        if (url.isHttps || Lan.privateBytes(url.host) == null || url.encodedPath != "/" || url.query != null) return null
        return url.newBuilder().host(url.host.replace('.', '-') + "." + DOMAIN).build()
    }

    /** The private address a fake server's [host] name stands for; null for any other host. */
    fun address(host: String): String? {
        val lower = host.lowercase()
        if (!lower.endsWith(".$DOMAIN")) return null
        val label = lower.removeSuffix(".$DOMAIN")
        if ('.' in label) return null
        return label.replace('-', '.').takeIf { Lan.privateBytes(it) != null }
    }

    /** The fake's names turned back into their addresses, with no lookup; GitHub's by the system's. */
    object Lookup : Dns {
        override fun lookup(hostname: String): List<InetAddress> {
            if (!hostname.lowercase().endsWith(".$DOMAIN")) return Dns.SYSTEM.lookup(hostname)
            val address = address(hostname) ?: throw UnknownHostException("only a fake server's name")
            val bytes = Lan.privateBytes(address) ?: throw UnknownHostException("only a fake server's name")
            return listOf(InetAddress.getByAddress(hostname, bytes))
        }
    }
}
