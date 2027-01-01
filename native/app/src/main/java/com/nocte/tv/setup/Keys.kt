package com.nocte.tv.setup

import com.nocte.tv.dev.Config

/**
 * The household's keys for what Jellyfin does not do, each optional (what needs one hides without it, as before): TMDb's
 * (Top 10 de la semana, the sagas, the services' titles), Gemini's (Ponme al día, ¿Qué me he perdido?, the rows Gemini
 * names, Buscar's requests), the Client ID of the household's Trakt app (the wizard's Trakt step, Ajustes › Trakt) and
 * the household's OpenSubtitles app key (the player's Buscar subtítulos; its account beside it: [SubsAccount]). Checked
 * by their form only: a key pasted whole passes, a cut one does not. Nothing here sends them anywhere.
 */
enum class KeyKind(val field: String) {
    TMDB("tmdb"),
    GEMINI("gemini"),
    TRAKT("trakt"),
    OPENSUBTITLES("opensubtitles");

    /**
     * Whether [value] has this key's form: a v3 key (32 hex digits) or a v4 token for TMDb, OpenSubtitles' 32 letters and
     * digits. Google's and Trakt's have no one form (Google's «AIza» and 35 more for years, «AQ.» and a longer tail with a
     * full stop since 2026; Trakt's 64 hex digits, then 43 of any kind), and Nocte refused the new ones until 0.8.2: of
     * those two, whatever is long enough and in one piece is taken.
     */
    fun fits(value: String): Boolean = when (this) {
        TMDB -> TMDB_V3.matches(value) || (value.length <= 1024 && TMDB_V4.matches(value))
        GEMINI -> GEMINI_KEY.matches(value)
        TRAKT -> TRAKT_ID.matches(value)
        OPENSUBTITLES -> OPENSUBTITLES_KEY.matches(value)
    }

    /** This key in [config], null when it has none. */
    fun of(config: Config?): String? = when (this) {
        TMDB -> config?.tmdbKey
        GEMINI -> config?.geminiKey
        TRAKT -> config?.traktClientId
        OPENSUBTITLES -> config?.openSubtitlesKey
    }

    companion object {
        private val TMDB_V3 = Regex("[0-9a-fA-F]{32}")
        private val TMDB_V4 = Regex("eyJ[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+")
        private val GEMINI_KEY = Regex("[!-~]{30,512}")
        private val TRAKT_ID = Regex("[!-~]{40,512}")
        private val OPENSUBTITLES_KEY = Regex("[A-Za-z0-9]{32}")

        /**
         * What was pasted, as a key: the quotes round it gone, and any space, line break or unseen mark a message or a
         * note left anywhere in it, since no key has one.
         */
        fun clean(value: String): String = value
            .filterNot { it.isWhitespace() || it.isISOControl() || it.category == CharCategory.FORMAT }
            .trim('"', '\'', '`', '“', '”', '‘', '’', '«', '»')

        /** [config] with each key given; a key not given stays as it was. */
        fun into(config: Config, keys: Map<KeyKind, String>): Config = config.copy(
            tmdbKey = keys[TMDB] ?: config.tmdbKey,
            geminiKey = keys[GEMINI] ?: config.geminiKey,
            traktClientId = keys[TRAKT] ?: config.traktClientId,
            openSubtitlesKey = keys[OPENSUBTITLES] ?: config.openSubtitlesKey,
        )
    }
}

/**
 * The household's OpenSubtitles account, beside its key on the phone's page: the user name (never the email: OpenSubtitles'
 * login takes the name) and the password, both or neither. A download counts against the account's day; without one it
 * goes on the key alone. Checked by form only, as the keys: the player's first download signs in (subs/).
 */
object SubsAccount {
    /** The page's fields. */
    const val USER = "osuser"
    const val PASSWORD = "ospassword"
    private const val LONGEST_USER = 64
    private const val LONGEST_PASSWORD = 128

    /** Why [user] and [password] cannot be kept; null when they can, or when neither came. */
    fun problem(user: String, password: String): Note? = when {
        user.isEmpty() && password.isEmpty() -> null
        '@' in user -> Note.SUBS_EMAIL
        user.isEmpty() || password.isEmpty() || user.length > LONGEST_USER || password.length > LONGEST_PASSWORD -> Note.SUBS_HALF
        else -> null
    }
}
