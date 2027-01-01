package com.nocte.tv.update

import org.json.JSONObject

/**
 * A version of Nocte as its releases name it (app/build.gradle.kts, native/tools/release.py): X.Y.Z, each part 0 to 999,
 * its tag vX.Y.Z and its code X·1 000 000 + Y·1 000 + Z, the versionCode both editions carry. Pure (UpdaterTest).
 */
data class Version(val major: Int, val minor: Int, val patch: Int) : Comparable<Version> {
    val code: Long get() = major * 1_000_000L + minor * 1_000L + patch
    val name: String get() = "$major.$minor.$patch"
    val tag: String get() = "v$name"

    override fun compareTo(other: Version): Int = code.compareTo(other.code)
    override fun toString(): String = name

    companion object {
        private val PATTERN = Regex("""v?(\d{1,3})\.(\d{1,3})\.(\d{1,3})""")

        /** "0.2.0" or "v0.2.0"; null for anything else (a build of the computer's own, "0.2.0-dev"). */
        fun parse(text: String?): Version? {
            val (major, minor, patch) = PATTERN.matchEntire(text?.trim() ?: return null)?.destructured ?: return null
            return Version(major.toInt(), minor.toInt(), patch.toInt())
        }
    }
}

/**
 * The latest release of Nocte's releases' repository as GitHub's API tells it (GET /repos/{owner}/{repo}/releases/latest):
 * its version from its tag, its notes (the Spanish notes file release.py published, which Novedades shows), and its
 * files: each edition's APK (NocteOS-X.Y.Z.apk, Nocte-X.Y.Z.apk) and SHA256SUMS, their SHA-256. GitHub's own digest of
 * a file (its "digest", sha256:...) is read too where it gives one. Pure (UpdaterTest).
 */
class Release(val version: Version, val notes: String, val assets: List<Asset>) {
    /** A file of the release: its name, where it downloads from, its size, and GitHub's SHA-256 of it when it says. */
    class Asset(val name: String, val url: String, val size: Long, val digest: String?)

    /** This edition's APK ([os]: NocteOS's, else the shared Nocte's), null when the release has none. */
    fun apk(os: Boolean): Asset? = assets.firstOrNull { it.name == apkName(os, version) }

    /** The release's SHA256SUMS. */
    val sums: Asset? get() = assets.firstOrNull { it.name == SUMS }

    companion object {
        const val SUMS = "SHA256SUMS"

        /** An edition's APK as release.py names it: NocteOS-X.Y.Z.apk, Nocte-X.Y.Z.apk. */
        fun apkName(os: Boolean, version: Version): String = (if (os) "NocteOS-" else "Nocte-") + version.name + ".apk"

        /**
         * GitHub's answer, or null when it is no release of Nocte's: a draft or a pre-release (which /latest never gives,
         * but a fake server might), or a tag that is no version.
         */
        fun parse(json: String): Release? {
            val root = runCatching { JSONObject(json) }.getOrNull() ?: return null
            if (root.optBoolean("draft") || root.optBoolean("prerelease")) return null
            val version = Version.parse(root.optString("tag_name")) ?: return null
            return Release(version, root.optString("body").replace("\r\n", "\n").trim(), assets(root))
        }

        /** The files of any release of GitHub's answer, a pre-release's too ([Deliveries]); none when it is no answer. */
        fun assets(json: String): List<Asset> = runCatching { JSONObject(json) }.getOrNull()?.let(::assets).orEmpty()

        private fun assets(root: JSONObject): List<Asset> {
            val files = root.optJSONArray("assets")
            return (0 until (files?.length() ?: 0)).mapNotNull { index ->
                val file = files?.optJSONObject(index) ?: return@mapNotNull null
                val name = file.optString("name").takeIf { it.isNotEmpty() } ?: return@mapNotNull null
                val url = file.optString("browser_download_url").takeIf { it.isNotEmpty() } ?: return@mapNotNull null
                Asset(name, url, file.optLong("size", -1L), digest(file.optString("digest")))
            }
        }

        /** GitHub's "sha256:<hex>" as the hex alone, lowercase; null for anything else. */
        fun digest(text: String?): String? = text?.trim()?.removePrefix("sha256:")?.lowercase()?.takeIf { SHA256.matches(it) }

        /**
         * SHA256SUMS as sha256sum writes it (release.py too): a line a file, its hex, a space, a space or a star (binary),
         * its name. Each file's hex, lowercase.
         */
        fun sums(text: String): Map<String, String> = text.lineSequence()
            .mapNotNull { line -> SUM_LINE.matchEntire(line.trim())?.destructured }
            .associate { (hex, name) -> name.trim() to hex.lowercase() }

        val SHA256 = Regex("[0-9a-f]{64}")
        private val SUM_LINE = Regex("""([0-9a-fA-F]{64}) [ *](.+)""")
    }
}
