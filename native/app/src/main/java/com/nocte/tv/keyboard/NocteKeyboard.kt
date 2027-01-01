package com.nocte.tv.keyboard

import android.inputmethodservice.InputMethodService
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.widget.FrameLayout
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.core.app.ActivityOptionsCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.nocte.tv.NocteApp
import com.nocte.tv.Out
import com.nocte.tv.search.Find
import com.nocte.tv.ui.NocteTheme
import com.nocte.tv.ui.VoiceInput
import com.nocte.tv.ui.fieldVoice
import com.nocte.tv.ui.look.Board
import com.nocte.tv.ui.look.LocalLook
import com.nocte.tv.ui.look.Look
import com.nocte.tv.ui.look.Looks
import com.nocte.tv.ui.look.Moves
import com.nocte.tv.ui.rememberEar
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Nocte's own keyboard, as Android's keyboards are: it writes in any app's field that asks the TV for one, and in Nocte's own
 * (docs/brisa: teclado, the household's choice of 30 December 2026: [WritePanel]). Netflix and YouTube draw theirs and never
 * ask. NocteOS's alone; Ajustes › Ajustes de Android switches it ([KeyboardSwitch]).
 *
 * What is written goes to the app and nowhere else: nothing is kept, nor logged. A search's words alone are looked for on the
 * household's own Jellyfin, for the titles under the keys ([KeyField.titles]).
 *
 * Its window takes no focus, as no keyboard's does: Android hands it each key first, and the remote's go to its panel. The
 * field's words are its own copy ([Writing.text]), set right a moment after by what the app says it has: asked away from the
 * main thread, where Nocte's own fields answer.
 */
class NocteKeyboard : InputMethodService(), LifecycleOwner, SavedStateRegistryOwner {
    private val registry = LifecycleRegistry(this)
    private val saved = SavedStateRegistryController.create(this)
    override val lifecycle: Lifecycle get() = registry
    override val savedStateRegistry: SavedStateRegistry get() = saved.savedStateRegistry

    private val scope = MainScope()
    private val now = Writing()
    private var look by mutableStateOf<Look?>(null)
    private var panel: Panel? = null
    private var reading: Job? = null
    private var finding: Job? = null
    /** Something chosen in the field: the next key takes its place. */
    private var chosen = false
    private var hear: () -> Unit = {}

    override fun onCreate() {
        super.onCreate()
        saved.performRestore(null)
        registry.currentState = Lifecycle.State.CREATED
        current = this
        KeyboardSwitch.seen(applicationContext)
    }

    override fun onDestroy() {
        if (current === this) current = null
        scope.cancel()
        registry.currentState = Lifecycle.State.DESTROYED
        super.onDestroy()
    }

    /** Never Android's whole-screen page of a field: the app stays in sight. */
    override fun onEvaluateFullscreenMode(): Boolean = false

    /** With a real keyboard at hand too: the remote is one to Android. */
    override fun onEvaluateInputViewShown(): Boolean {
        super.onEvaluateInputViewShown()
        return true
    }

    override fun onCreateInputView(): View {
        window.window?.decorView?.let {
            it.setViewTreeLifecycleOwner(this)
            it.setViewTreeSavedStateRegistryOwner(this)
        }
        window.window?.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
        return Panel().also { panel = it }
    }

    /** The panel floats: the app keeps its whole screen, nothing of it pushed up. */
    override fun onComputeInsets(outInsets: Insets) {
        super.onComputeInsets(outInsets)
        val foot = window.window?.decorView?.height ?: return
        outInsets.contentTopInsets = foot
        outInsets.visibleTopInsets = foot
        outInsets.touchableInsets = Insets.TOUCHABLE_INSETS_FRAME
    }

    override fun onStartInputView(info: EditorInfo, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        look = Looks.load(this)
        val field = KeyField.of(info.inputType, info.imeOptions, info.actionId.takeIf { info.actionLabel != null && it != 0 })
            .let { if (info.packageName == APPS_SHOP) it.copy(titles = false) else it }
        // The same field again (an app that starts its search over at each letter): the focus stays where it is
        if (!restarting || field != now.field) now.turn++
        now.field = field
        now.app = nameOf(info.packageName)
        now.text = info.getInitialTextBeforeCursor(TAIL, 0)?.toString().orEmpty()
        now.upper = !field.secret && info.initialCapsMode != 0
        now.titles = emptyList()
        chosen = info.initialSelStart != info.initialSelEnd
        now.open = true
        read()
        find()
        Out.i("keyboard: open (${field.finish.name.lowercase()}${if (field.secret) ", a password" else ""})")
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        now.open = false
        reading?.cancel()
        finding?.cancel()
        now.text = ""
        now.titles = emptyList()
        super.onFinishInputView(finishingInput)
    }

    override fun onWindowShown() {
        super.onWindowShown()
        registry.currentState = Lifecycle.State.RESUMED
        panel?.compose?.requestFocus()
    }

    override fun onWindowHidden() {
        registry.currentState = Lifecycle.State.CREATED
        super.onWindowHidden()
    }

    override fun onUpdateSelection(oldSelStart: Int, oldSelEnd: Int, newSelStart: Int, newSelEnd: Int, candidatesStart: Int, candidatesEnd: Int) {
        super.onUpdateSelection(oldSelStart, oldSelEnd, newSelStart, newSelEnd, candidatesStart, candidatesEnd)
        chosen = newSelStart != newSelEnd
        if (isInputViewShown) read()
    }

    // ----- the remote's keys ------------------------------------------------------------------------------------------

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean = key(event) || super.onKeyDown(keyCode, event)

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean = key(event) || super.onKeyUp(keyCode, event)

    /** The arrows and OK are the panel's while it shows, whatever it does with them; Back ends the listening, then Android's way. */
    private fun key(event: KeyEvent): Boolean {
        if (!isInputViewShown) return false
        if (event.keyCode == KeyEvent.KEYCODE_BACK && VoiceInput.now?.on == true) {
            if (event.action == KeyEvent.ACTION_UP) VoiceInput.cancelNow()
            return true
        }
        if (event.keyCode !in OURS) return false
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) Moves.key()
        panel?.compose?.let {
            if (!it.hasFocus()) it.requestFocus()
            it.dispatchKeyEvent(event)
        }
        return true
    }

    // ----- what the keys do -------------------------------------------------------------------------------------------

    private val keys = object : WriteKeys {
        override fun type(text: String) {
            currentInputConnection?.commitText(text, 1) ?: return
            now.text += text
            if (!now.field.secret) now.upper = false
            after()
        }

        override fun erase() {
            val to = currentInputConnection ?: return
            when {
                chosen -> to.commitText("", 1)
                // Nothing known of it: the key itself, which an app that tells nothing of its field still understands
                now.text.isEmpty() -> sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL)
                else -> to.deleteSurroundingTextInCodePoints(1, 0)
            }
            now.text = shorter(now.text)
            after()
        }

        override fun clear() {
            wipe()
            after()
        }

        override fun take(title: String) {
            wipe()
            currentInputConnection?.commitText(title, 1)
            now.text = title
            now.titles = emptyList()
            read()
        }

        override fun capitals() {
            now.upper = !now.upper
        }

        override fun voice() = hear()

        override fun done() {
            val action = now.field.action
            if (action != null) currentInputConnection?.performEditorAction(action)
            // The next field asks for the keyboard itself, or the app puts it away
            if (now.field.finish != Finish.NEXT) requestHideSelf(0)
        }
    }

    private fun wipe() {
        currentInputConnection?.deleteSurroundingText(WHOLE, WHOLE)
        now.text = ""
    }

    private fun after() {
        chosen = false
        read()
        find()
    }

    /** The field as the app has it, once the keys rest: it may change what is written, or hold something else. */
    private fun read() {
        reading?.cancel()
        reading = scope.launch {
            delay(SETTLE_MS)
            val field = currentInputConnection ?: return@launch
            val (text, caps) = withContext(Dispatchers.IO) {
                runCatching { field.getTextBeforeCursor(TAIL, 0)?.toString() to field.getCursorCapsMode(currentInputEditorInfo?.inputType ?: 0) }
                    .getOrDefault(null to 0)
            }
            if (text != null && text != now.text) {
                now.text = text
                find()
            }
            if (!now.field.secret) now.upper = caps != 0
        }
    }

    /** The household's titles with these words, for a search alone. */
    private fun find() {
        finding?.cancel()
        val typed = now.text.trim()
        if (!now.field.titles || typed.length < Find.LETTERS) {
            if (!now.choosing) now.titles = emptyList()
            return
        }
        finding = scope.launch {
            delay(FIND_MS)
            val server = NocteApp.of(this@NocteKeyboard).server() ?: return@launch
            val found = try {
                withContext(Dispatchers.IO) { server.search(typed) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Out.i("keyboard: no titles (${e.javaClass.simpleName})")
                return@launch
            }
            val names = Find.blend(found.movies, found.series, typed) { it.name }.map { it.name }
            if (!now.choosing) now.titles = offered(names, typed)
        }
    }

    private fun nameOf(app: String?): String = runCatching {
        packageManager.getApplicationLabel(packageManager.getApplicationInfo(app ?: packageName, 0)).toString()
    }.getOrDefault("")

    /** The keyboard's one view, as tall as the screen: Android lays a keyboard along the foot, only as tall as it asks. */
    private inner class Panel : FrameLayout(this@NocteKeyboard) {
        val compose = ComposeView(context)

        init {
            compose.isFocusable = true
            compose.isFocusableInTouchMode = true
            compose.setContent {
                NocteTheme {
                    CompositionLocalProvider(LocalLook provides (look ?: return@NocteTheme), LocalActivityResultRegistryOwner provides nobody) {
                        Board {
                            val ear = rememberEar(onHeard = { keys.type(it) })
                            hear = { if (ear.on) ear.stop() else ear.listen() }
                            WritePanel(now, remember(ear) { ear.fieldVoice() }, keys)
                        }
                    }
                }
            }
            addView(compose, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        }

        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
            val tall = getSystemService(WindowManager::class.java).maximumWindowMetrics.bounds.height()
            super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(tall, MeasureSpec.EXACTLY))
        }

        override fun generateDefaultLayoutParams(): LayoutParams =
            LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
    }

    companion object {
        /** Play Store: its search looks for apps, never a film. */
        private const val APPS_SHOP = "com.android.vending"

        /** The keyboard while Android has it on: the phone writes in it ([write]) and moves in it ([press]). */
        private var current: NocteKeyboard? = null

        /** The phone's words, in the field that is open; false where none is. On the main thread. */
        fun write(words: String): Boolean {
            val board = current?.takeIf { it.isInputViewShown } ?: return false
            board.keys.type(words)
            return true
        }

        /** A key of the phone's, while the keyboard shows; false where it is not the keyboard's. On the main thread. */
        fun press(code: Int): Boolean {
            val board = current?.takeIf { it.isInputViewShown } ?: return false
            if (code == KeyEvent.KEYCODE_BACK && VoiceInput.now?.on != true) {
                board.requestHideSelf(0)
                return true
            }
            return board.key(KeyEvent(KeyEvent.ACTION_DOWN, code)) && board.key(KeyEvent(KeyEvent.ACTION_UP, code))
        }

        /** What is left of [text] without its last letter, a letter of two halves whole. Pure, tested. */
        internal fun shorter(text: String): String =
            if (text.isEmpty()) text else text.substring(0, text.offsetByCodePoints(text.length, -1))

        /** The titles to offer for what is [typed]: never the one written already, nor one twice. Pure, tested. */
        internal fun offered(names: List<String>, typed: String): List<String> =
            Find.suggestions(listOf(names.map { Find.Suggested(it, Unit) }), typed, OFFERED).map { it.text }

        private const val OFFERED = 3
        /** As much of a field as the panel can show of it. */
        private const val TAIL = 200
        /** More than any field a remote writes holds. */
        private const val WHOLE = 4_000
        private const val SETTLE_MS = 150L
        private const val FIND_MS = 300L
        private val OURS = setOf(KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT,
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER)

        /** Google's voice window needs a page to come back to, which a keyboard is not: where Nocte cannot listen itself, Voz does nothing more. */
        private val nobody = object : ActivityResultRegistryOwner {
            override val activityResultRegistry = object : ActivityResultRegistry() {
                override fun <I, O> onLaunch(requestCode: Int, contract: ActivityResultContract<I, O>, input: I, options: ActivityOptionsCompat?) =
                    throw android.content.ActivityNotFoundException()
            }
        }
    }
}
