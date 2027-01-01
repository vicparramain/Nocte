package com.nocte.tv.setup

import android.content.Context
import com.nocte.tv.R
import com.nocte.tv.phone.PhoneHostAndroid
import com.nocte.tv.phone.PhoneLook
import com.nocte.tv.ui.look.Brisa

/**
 * The phone page's words in the TV's language (setup_strings.xml, English and Spanish) and its pages: the form, the done page and
 * the closed one. The look on the phone: the TV's own, Brisa (phone/PhoneLook.kt and
 * assets/phone/brisa.css), written out whole within the page ([style], [mark]), with no script, no font and no picture to load.
 */
data class PhoneWords(
    val lang: String,
    val eyebrow: String,
    val titles: Map<PhoneAsk, String>,
    val intros: Map<PhoneAsk, String>,
    /** Each field's label, by its name. */
    val labels: Map<String, String>,
    /** Each field's example or help, by its name. */
    val hints: Map<String, String>,
    val codeLabel: String,
    val codeHint: String,
    val send: String,
    val privacy: String,
    val doneTitle: String,
    val wrongCode: String,
    val empty: String,
    val tooLong: String,
    val failed: String,
    val closedTitle: String,
    val closedNote: String,
    /** The TV's look ([PhoneLook]) with Brisa's pieces, the brand's mark in its accent, and the phone's own controls' scheme. */
    val style: String = "",
    val mark: String = "",
    val scheme: String = "dark",
) {
    /** The form for [ask]: [note] over it, the code [prefilled] when the QR code brought it, [kept] values back in. */
    fun formPage(ask: PhoneAsk, note: String? = null, kept: Map<String, String> = emptyMap(), prefilled: String? = null): String {
        val rows = StringBuilder()
        rows.append(field("code", codeLabel, prefilled.orEmpty(), codeHint, "text",
            " inputmode=\"numeric\" pattern=\"[0-9 ]*\" maxlength=\"7\" autocomplete=\"one-time-code\""))
        for (item in ask.fields) {
            val type = when {
                item.name == "password" || item.name == SubsAccount.PASSWORD -> "password"
                item.url -> "url"
                else -> "text"
            }
            val value = if (item.secret) "" else kept[item.name].orEmpty()
            rows.append(field(item.name, labels[item.name].orEmpty(), value, hints[item.name].orEmpty(), type,
                if (item.name == "password") " autocomplete=\"current-password\"" else " autocomplete=\"off\""))
        }
        val body = "<p class=\"eyebrow\">${escape(eyebrow)}</p><h1>${escape(titles[ask].orEmpty())}</h1>" +
            "<p>${escape(intros[ask].orEmpty())}</p>" +
            (note?.let { "<p class=\"note\">${escape(it)}</p>" } ?: "") +
            "<form method=\"post\" action=\"/\">$rows<button type=\"submit\" class=\"wide\">${escape(send)}</button></form>" +
            "<p class=\"small\">${escape(privacy)}</p>"
        return page(titles[ask].orEmpty(), body)
    }

    /** What the phone sees once the TV took the values. */
    fun donePage(note: String): String =
        page(doneTitle, "<p class=\"eyebrow\">${escape(eyebrow)}</p><h1>${escape(doneTitle)}</h1><p class=\"done\">${escape(note)}</p>")

    /** What the phone sees once the page closed. */
    fun closedPage(): String =
        page(closedTitle, "<p class=\"eyebrow\">${escape(eyebrow)}</p><h1>${escape(closedTitle)}</h1><p>${escape(closedNote)}</p>")

    private fun field(name: String, label: String, value: String, hint: String, type: String, extra: String): String =
        "<label for=\"$name\">${escape(label)}</label><input id=\"$name\" name=\"$name\" type=\"$type\" " +
            "value=\"${escape(value)}\" autocapitalize=\"off\" autocorrect=\"off\" spellcheck=\"false\"$extra" +
            (if (hint.isNotEmpty()) " placeholder=\"${escape(hint)}\"" else "") + ">"

    private fun page(title: String, body: String): String = """<!doctype html>
<html lang="$lang"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<meta name="color-scheme" content="$scheme">
<meta name="robots" content="noindex">
<title>${escape(title)}</title>
<style>
$style
main{max-width:480px;margin:0 auto;padding:22px 16px 40px}
.brand{margin:0 0 18px}
.card{padding:26px 20px 24px}
h1{margin:10px 0 12px}
.card p{margin:0 0 16px;color:var(--t2)}
.card p.eyebrow{margin:0;color:var(--accent)}
.card p.note{color:var(--danger)}
.card p.done{margin:0;color:var(--t1)}
.card p.small{margin:18px 0 0;font-size:14px;color:var(--t3)}
.wide{margin-top:26px}
</style></head>
<body><main><div class="brand">$mark<span>Nocte</span></div><div class="card">$body</div></main></body></html>
"""

    companion object {
        fun escape(text: String): String = buildString(text.length) {
            for (c in text) when (c) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&#39;")
                else -> append(c)
            }
        }

        /** The words in the TV's language. */
        fun of(context: Context): PhoneWords {
            fun s(id: Int) = context.getString(id)
            val look = PhoneLook(Brisa.look, Brisa.accent)
            return PhoneWords(
                style = look.tokens() + PhoneHostAndroid.piece(context).toString(Charsets.UTF_8), mark = look.mark(), scheme = look.scheme,
                lang = context.resources.configuration.locales[0]?.language ?: "es",
                eyebrow = s(R.string.setup_phone_eyebrow),
                titles = mapOf(PhoneAsk.ADDRESS to s(R.string.setup_phone_address_title),
                    PhoneAsk.ACCOUNT to s(R.string.setup_phone_account_title), PhoneAsk.KEYS to s(R.string.setup_phone_keys_title)),
                intros = mapOf(PhoneAsk.ADDRESS to s(R.string.setup_phone_address_intro),
                    PhoneAsk.ACCOUNT to s(R.string.setup_phone_account_intro), PhoneAsk.KEYS to s(R.string.setup_phone_keys_intro)),
                labels = mapOf("address" to s(R.string.setup_phone_address_label), "user" to s(R.string.setup_user),
                    "password" to s(R.string.setup_password), "tmdb" to s(R.string.setup_key_tmdb_label),
                    "gemini" to s(R.string.setup_key_gemini_label), "trakt" to s(R.string.setup_key_trakt_label),
                    "opensubtitles" to s(R.string.setup_key_opensubtitles_label),
                    SubsAccount.USER to s(R.string.setup_opensubtitles_user),
                    SubsAccount.PASSWORD to s(R.string.setup_opensubtitles_password)),
                hints = mapOf("address" to s(R.string.setup_address_hint), "tmdb" to s(R.string.setup_key_optional),
                    "gemini" to s(R.string.setup_key_optional), "trakt" to s(R.string.setup_key_optional),
                    "opensubtitles" to s(R.string.setup_key_optional), SubsAccount.USER to s(R.string.setup_opensubtitles_user_hint),
                    SubsAccount.PASSWORD to s(R.string.setup_key_optional)),
                codeLabel = s(R.string.setup_phone_code_label),
                codeHint = s(R.string.setup_phone_code_hint),
                send = s(R.string.setup_phone_send),
                privacy = s(R.string.setup_phone_privacy),
                doneTitle = s(R.string.setup_phone_done_title),
                wrongCode = s(R.string.setup_phone_wrong_code),
                empty = s(R.string.setup_phone_empty),
                tooLong = s(R.string.setup_phone_too_long),
                failed = s(R.string.setup_phone_failed),
                closedTitle = s(R.string.setup_phone_closed_title),
                closedNote = s(R.string.setup_phone_closed_note),
            )
        }
    }
}
