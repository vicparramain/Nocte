package com.nocte.tv.keyboard

import android.text.InputType
import android.view.inputmethod.EditorInfo

/** What Listo does in the app's field, and so its word: its search, the next field, or what is written taken. */
enum class Finish { SEARCH, NEXT, DONE }

/**
 * The field of an app Nocte's keyboard writes in, as the app describes it ([of]). [secret]: a password, shown as dots, kept
 * nowhere and suggested nothing. [titles]: a search, the one field whose words are looked for among the household's titles;
 * nothing written anywhere else is asked to anyone. [numbers]: the figures first. [action]: what the app asks Listo for, null
 * where it asks for nothing (Listo then only puts the keyboard away).
 */
data class KeyField(val secret: Boolean = false, val titles: Boolean = false, val numbers: Boolean = false,
                    val finish: Finish = Finish.DONE, val action: Int? = null) {
    companion object {
        /** From what the app says of it: [EditorInfo.inputType], its imeOptions, and its own action where it has one. */
        fun of(inputType: Int, imeOptions: Int, ownAction: Int? = null): KeyField {
            val kind = inputType and InputType.TYPE_MASK_CLASS
            val variation = inputType and InputType.TYPE_MASK_VARIATION
            val secret = kind == InputType.TYPE_CLASS_TEXT && variation in PASSWORDS ||
                kind == InputType.TYPE_CLASS_NUMBER && variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD
            val asked = imeOptions and EditorInfo.IME_MASK_ACTION
            val action = ownAction ?: asked.takeIf { it != EditorInfo.IME_ACTION_NONE && it != EditorInfo.IME_ACTION_UNSPECIFIED }
            val search = asked == EditorInfo.IME_ACTION_SEARCH
            return KeyField(
                secret = secret,
                titles = search && !secret && kind == InputType.TYPE_CLASS_TEXT &&
                    imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING == 0 && variation !in ADDRESSES,
                numbers = kind == InputType.TYPE_CLASS_NUMBER || kind == InputType.TYPE_CLASS_PHONE || kind == InputType.TYPE_CLASS_DATETIME,
                finish = when (asked) {
                    EditorInfo.IME_ACTION_SEARCH -> Finish.SEARCH
                    EditorInfo.IME_ACTION_NEXT -> Finish.NEXT
                    else -> Finish.DONE
                },
                action = action)
        }

        private val PASSWORDS = setOf(InputType.TYPE_TEXT_VARIATION_PASSWORD, InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
            InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD)
        private val ADDRESSES = setOf(InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS, InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS,
            InputType.TYPE_TEXT_VARIATION_URI)
    }
}
