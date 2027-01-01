package com.nocte.tv.setup

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/**
 * Jellyfin's address as the household gives it (typed on the TV, sent from the phone, or found on the home network) and
 * the addresses worth trying for it, as Jellyfin's own apps try them: with a scheme, that one alone; without, https
 * first, then Jellyfin's own http port, then plain http. The first that answers as Jellyfin is the one kept, as the
 * server's redirects leave it ([baseOf]).
 */
object Addresses {
    /** Jellyfin's own http port, where a server on the home network answers. */
    const val JELLYFIN_PORT = 8096
    private const val LONGEST = 512

    /** The addresses to try, in order; empty when [input] cannot be one (spaces, no host, another scheme). */
    fun candidates(input: String): List<String> {
        val text = input.trim().trimEnd('/')
        if (text.isEmpty() || text.length > LONGEST || text.any { it.isWhitespace() || it.isISOControl() }) return emptyList()
        val scheme = text.substringBefore("://", "").lowercase()
        val tries = when {
            scheme == "https" || scheme == "http" -> listOf(scheme + text.substring(scheme.length))
            text.contains("://") -> return emptyList()
            hasPort(text) -> listOf("https://$text", "http://$text")
            else -> listOf("https://$text", "http://${withPort(text)}", "http://$text")
        }
        return tries.mapNotNull(::normal).distinct()
    }

    /** [address] as Nocte keeps it: http or https, a host, its path without the last slash; null when it is none. */
    fun normal(address: String): String? {
        val url = address.trim().toHttpUrlOrNull() ?: return null
        if (url.host.isEmpty() || url.username.isNotEmpty() || url.password.isNotEmpty()) return null
        if (url.encodedQuery != null || url.encodedFragment != null) return null
        return url.newBuilder().build().toString().trimEnd('/')
    }

    /** The server's address from the address its public info came from, after its redirects: that route taken off. */
    fun baseOf(infoUrl: String): String? {
        val url = infoUrl.toHttpUrlOrNull() ?: return null
        val path = url.encodedPath
        if (!path.endsWith(INFO, ignoreCase = true)) return null
        return normal(url.newBuilder().encodedPath(path.dropLast(INFO.length).ifEmpty { "/" }).query(null).build().toString())
    }

    /** The host alone, for the screens: "jellyfin.example.org", "192.168.1.20". */
    fun hostOf(address: String): String = address.toHttpUrlOrNull()?.host ?: address

    /**
     * Jellyfin's own web page for Quick Connect at [base], with [code] in it: what the wizard's picture opens on the phone, so
     * nobody looks for the page nor types the code (a Jellyfin whose web leaves the code out of the address still opens there).
     */
    fun quickConnect(base: String, code: String): String = base.trimEnd('/') + "/web/#/quickconnect?code=" + code

    /** The route the public info is read at, under the server's path. */
    const val INFO = "/System/Info/Public"

    private fun hasPort(text: String): Boolean {
        val hostPort = text.substringBefore('/')
        // An IPv6 literal in brackets: its port after the bracket
        val afterHost = if (hostPort.startsWith("[")) hostPort.substringAfter(']', "") else hostPort
        return afterHost.contains(':')
    }

    private fun withPort(text: String): String {
        val slash = text.indexOf('/')
        return if (slash < 0) "$text:$JELLYFIN_PORT" else text.substring(0, slash) + ":$JELLYFIN_PORT" + text.substring(slash)
    }
}
