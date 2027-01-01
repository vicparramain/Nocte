package com.nocte.tv.setup

import com.nocte.tv.ui.look.PageLoading
import com.nocte.tv.ui.look.Arrival
import com.nocte.tv.ui.look.fadesWhole
import com.nocte.tv.ui.look.ListRow
import androidx.annotation.StringRes
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nocte.tv.NocteApp
import com.nocte.tv.Out
import com.nocte.tv.R
import com.nocte.tv.Source
import com.nocte.tv.Sources
import com.nocte.tv.phone.PhoneServer
import com.nocte.tv.phone.PhoneService
import com.nocte.tv.phone.PhoneState
import com.nocte.tv.trakt.TraktShown
import com.nocte.tv.ui.EDITION_SOURCES
import com.nocte.tv.ui.SourceSwitches
import com.nocte.tv.ui.TraktAsk
import com.nocte.tv.ui.TraktDialog
import com.nocte.tv.ui.look.Appear
import com.nocte.tv.ui.look.Icons
import com.nocte.tv.ui.look.LocalFrost
import com.nocte.tv.ui.look.LocalLook
import com.nocte.tv.ui.look.LocalSettingsBar
import com.nocte.tv.ui.look.Look
import com.nocte.tv.ui.look.LookChoices
import com.nocte.tv.ui.look.Motion
import com.nocte.tv.ui.look.NoQrCard
import com.nocte.tv.ui.look.QrCard
import com.nocte.tv.ui.look.RowChevron
import com.nocte.tv.ui.look.RowValue
import com.nocte.tv.ui.look.SettingsBar
import com.nocte.tv.ui.look.SettingsSheet
import com.nocte.tv.ui.look.Space
import com.nocte.tv.ui.look.StepArrival
import com.nocte.tv.ui.look.StepBar
import com.nocte.tv.ui.look.StepCard
import com.nocte.tv.ui.look.StepCode
import com.nocte.tv.ui.look.StepFoot
import com.nocte.tv.ui.look.StepGrid
import com.nocte.tv.ui.look.StepLine
import com.nocte.tv.ui.look.SmallNote
import com.nocte.tv.ui.look.StepPage
import com.nocte.tv.ui.look.WaitCard
import com.nocte.tv.ui.look.WallpaperGround
import com.nocte.tv.ui.look.helps
import com.nocte.tv.ui.look.lookTitle
import com.nocte.tv.ui.sourcesPhrase
import kotlinx.coroutines.android.awaitFrame
import kotlinx.coroutines.delay

/**
 * The first-run wizard on the TV: Nocte's first start with no config opens it instead of an Inicio with nothing to show,
 * and Ajustes › Configuración opens it again ([again]). [onLook]: Bienvenida's look, saved as Ajustes saves it; [onDone]
 * once Listo's Ir a Inicio is pressed, [onCancel] when Back leaves a run from Ajustes, [onLater] when a first start's
 * Bienvenida says Ahora no (Inicio with the apps alone: [AppsOnly]).
 */
@Composable
fun SetupScreen(again: Boolean, onLook: (Look) -> Unit, onDone: () -> Unit, onCancel: () -> Unit, onLater: () -> Unit = {}) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val host = remember { SetupHostAndroid(context) }
    val model = remember { SetupModel(host, scope, again) }
    DisposableEffect(model) { onDispose { model.close() } }
    // Its states in the log, by name alone: what the TV's checks wait for
    val state = if (model.step == Step.JELLYFIN) model.jellyfin.javaClass.simpleName.lowercase() else model.step.name.lowercase()
    LaunchedEffect(state) { Out.i("setup: $state") }
    LaunchedEffect(Unit) {
        awaitFrame()
        Out.ready("setup")
    }
    SetupContent(model, onLook, onDone = {
        model.close()
        onDone()
    }, onCancel = {
        model.close()
        onCancel()
    }, onLater = {
        model.close()
        onLater()
    })
}

/**
 * The wizard as [model] has it, as Brisa drew it (board 26; native/docs/brisa/make.py's asistente()): each step a page on
 * the look's ground, the steps' bar at its top and the keys at its foot staying as the pages come and go between them
 * (ui/look/StepParts.kt). The shots draw it with invented states. Back goes a state back; on Bienvenida it is the TV's own
 * Back on a first start (Nocte as the home keeps it), and closes a run from Ajustes. A first start's Bienvenida offers
 * Ahora no ([onLater]).
 */
@Composable
internal fun SetupContent(model: SetupModel, onLook: (Look) -> Unit, onDone: () -> Unit, onCancel: () -> Unit,
                          onLater: () -> Unit = {}) {
    // Whether the wizard took the last Back's press: its release goes the same way, so Android never acts on a Back
    // the wizard used (nor the wizard on one it let go)
    val tookBack = remember { booleanArrayOf(false) }
    // Conectar Trakt's dialog over the wizard (the Trakt step's Conectar): it takes the keys and its own Back
    var traktAsking by remember { mutableStateOf(false) }
    val bar = remember { SettingsBar() }
    // What the foot says where the focused piece has nothing of its own to say
    val later = stringResource(R.string.setup_later)
    LaunchedEffect(later) { bar.section(later, "") }
    // It fades in over what it opened on, its ground with it
    val opened = remember { Arrival() }
    LaunchedEffect(Unit) { opened.come() }
    // A screen about no title: nothing of an artwork in its pieces
    CompositionLocalProvider(LocalSettingsBar provides bar, LocalFrost provides null) {
        Box(Modifier
            .fillMaxSize()
            .fadesWhole(opened)
            .onPreviewKeyEvent { event ->
                if (event.key != Key.Back) return@onPreviewKeyEvent false
                if (traktAsking) {
                    // The dialog's: its release, once it has gone, is the wizard's to swallow
                    if (event.type == KeyEventType.KeyDown) tookBack[0] = true
                    return@onPreviewKeyEvent false
                }
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent tookBack[0]
                tookBack[0] = when (model.back()) {
                    SetupModel.Back.HANDLED -> true
                    SetupModel.Back.CLOSE -> {
                        onCancel()
                        true
                    }
                    SetupModel.Back.LEAVE -> false
                }
                tookBack[0]
            }) {
            WallpaperGround()
            Steps(model)
            Box(Modifier.fillMaxSize().focusGroup()) {
                val kind = if (model.step == Step.JELLYFIN) model.jellyfin.javaClass.name else model.step.name
                key(kind) {
                    StepArrival {
                        when (model.step) {
                            Step.WELCOME -> Welcome(model, onLook, onLater)
                            Step.SOURCES -> SourcesStep(model)
                            Step.JELLYFIN -> Jellyfin(model)
                            Step.KEYS -> Keys(model)
                            Step.TRAKT -> TraktStep(model, traktAsking, onConnect = { traktAsking = true })
                            Step.PHONE -> PhoneStep(model)
                            Step.DONE -> Done(model, onDone)
                        }
                    }
                }
            }
            Foot(model, bar, Modifier.align(Alignment.BottomStart))
            if (traktAsking) TraktDialog(TraktAsk.SIGN_IN) { traktAsking = false }
        }
    }
}

/** Whether the wizard goes through this step: with Jellyfin off in Fuentes, its own, the keys' and Trakt's are passed by. */
private fun Step.runs(): Boolean = when (this) {
    Step.JELLYFIN, Step.KEYS, Step.TRAKT -> Sources.on(Source.JELLYFIN)
    else -> true
}

/** The steps' bar at the page's top: which run, which one is on, «Paso 3 de 7». */
@Composable
private fun Steps(model: SetupModel) {
    val steps = Step.entries.map { it.runs() }
    val at = model.step.ordinal
    StepBar(steps, at, stringResource(R.string.setup_step_count, steps.take(at + 1).count { it }, steps.count { it }),
        Modifier.padding(start = StepGrid.SIDE.dp, top = StepGrid.BAR_TOP.dp))
}

/** The page's foot: the keys the focused piece takes and what it is for. Of its own, so a focus moving composes nothing else. */
@Composable
private fun Foot(model: SetupModel, bar: SettingsBar, modifier: Modifier = Modifier) = StepFoot(footKeys(bar.hint, backWord(model)), modifier, bar.sectionHelp)

/** What Back does on [model]'s page: closes a run from Ajustes on Bienvenida, nothing on a first start's or once signed in. */
@Composable
private fun backWord(model: SetupModel): String = when {
    model.step == Step.WELCOME -> if (model.again) stringResource(R.string.settings_hint_close) else ""
    model.step == Step.JELLYFIN && model.jellyfin is JellyfinState.SignedIn -> ""
    else -> stringResource(R.string.setup_hint_back)
}

/**
 * Bienvenida: what the wizard does, and at its right how Nocte looks, Ajustes › Pantalla y aspecto's own choices, which the
 * wizard follows at once (the foot says so). On a first start, Ahora no beside Empezar: Inicio with the apps alone, for a day
 * the household's Jellyfin cannot be reached ([onLater], [AppsOnly]), its help in the foot; a run from Ajustes has Back for it.
 */
@Composable
private fun Welcome(model: SetupModel, onLook: (Look) -> Unit, onLater: () -> Unit) {
    val look = LocalLook.current
    val start = remember { FocusRequester() }
    FocusFirst(start)
    StepPage(stringResource(R.string.setup_welcome_title), eyebrow = stringResource(R.string.setup_step_welcome),
        body = stringResource(R.string.setup_welcome_body), words = StepGrid.WORDS_BESIDE, aside = {
            Column(Modifier.width(StepGrid.CHOICE_W.dp), Arrangement.spacedBy(Space.S16.dp)) {
                LookChoices(look, onLook, stringResource(R.string.setup_hint_apply))
            }
        }, buttons = {
            StepButton(stringResource(R.string.setup_start), Icons.arrowRight, model::toSources, Modifier.focusRequester(start), primary = true)
            if (!model.again) {
                StepButton(stringResource(R.string.setup_not_now), Icons.clock, onLater, help = stringResource(R.string.ahora_welcome_note))
            }
        })
}

/**
 * Fuentes (native/docs/roadmap.md, step 3): what the household wants to watch, a switch a source as Ajustes › Fuentes has
 * them ([SourceSwitches]: Tu Jellyfin, En directo, Música, Juegos, Tus apps y servicios), every one on at first; Seguir
 * goes on to Jellyfin, or without it to the phone ([SetupModel.fromSources]). The focus starts on Seguir.
 */
@Composable
private fun SourcesStep(model: SetupModel) {
    val next = remember { FocusRequester() }
    FocusFirst(next)
    StepPage(stringResource(R.string.setup_sources_title), eyebrow = stringResource(R.string.setup_step_sources),
        body = stringResource(R.string.setup_sources_body), words = StepGrid.WORDS_BESIDE, aside = {
            Column(Modifier.width(StepGrid.CHOICE_W.dp), Arrangement.spacedBy(SettingsSheet.ROW_GAP.dp)) {
                SourceSwitches(first = null, unset = R.string.source_jellyfin_next)
            }
        }, buttons = {
            StepButton(stringResource(R.string.setup_next), Icons.arrowRight, model::fromSources, Modifier.focusRequester(next), primary = true)
        })
}

/** The Jellyfin step, by its state. */
@Composable
private fun Jellyfin(model: SetupModel) {
    when (val state = model.jellyfin) {
        is JellyfinState.Finding -> Finding(model, state)
        is JellyfinState.Typing -> Typing(model, state)
        is JellyfinState.Phone -> Phone(model, state)
        is JellyfinState.Checking -> Waiting(stringResource(R.string.setup_checking), Addresses.hostOf(state.address))
        is JellyfinState.Problem -> Problem(model, state)
        is JellyfinState.Code -> Code(model, state)
        is JellyfinState.Password -> Password(model, state)
        is JellyfinState.SigningIn -> Waiting(stringResource(R.string.setup_signing_in), state.server.info.name)
        is JellyfinState.SignedIn -> SignedIn(model, state)
        is JellyfinState.Current -> Current(model, state)
    }
}

/** The Jellyfin step's eyebrow. */
@Composable
private fun yourJellyfin(): String = stringResource(R.string.setup_step_jellyfin)

/**
 * Busca tu Jellyfin: the wait where the Jellyfins found will be, then each as a row (its name, its address, OK picks it);
 * with none, writing its address is the step's own button. A home without Jellyfin goes on without it.
 */
@Composable
private fun Finding(model: SetupModel, state: JellyfinState.Finding) {
    val context = LocalContext.current
    val first = remember { FocusRequester() }
    val type = remember { FocusRequester() }
    val found = state.found.take(MOST_FOUND)
    val waiting = state.searching && found.isEmpty()
    FocusFirst(if (found.isNotEmpty()) first else type)
    StepPage(stringResource(R.string.setup_find_title), eyebrow = yourJellyfin(), body = when {
        waiting -> null
        found.isEmpty() -> stringResource(R.string.setup_find_none)
        else -> stringResource(R.string.setup_find_found)
    }, tight = found.isNotEmpty(), buttons = {
        StepButton(stringResource(R.string.setup_type), Icons.keyboard, model::type, Modifier.focusRequester(type), primary = found.isEmpty())
        StepButton(stringResource(R.string.setup_from_phone), Icons.phone, { model.phone(PhoneAsk.ADDRESS) })
        if (!state.searching) StepButton(stringResource(R.string.setup_search_again), Icons.search, model::find)
        if (model.config == null) StepButton(stringResource(R.string.setup_find_without), Icons.arrowRight, {
            Sources.set(context, Source.JELLYFIN, false)
            model.without()
        }, help = stringResource(R.string.setup_find_without_note))
    }, needs = if (waiting) ({ WaitCard(stringResource(R.string.setup_find_searching)) }) else if (found.isEmpty()) null else ({
        Column(verticalArrangement = Arrangement.spacedBy(SettingsSheet.ROW_GAP.dp)) {
            found.forEachIndexed { index, server ->
                ListRow(server.name.ifEmpty { stringResource(R.string.setup_found_unnamed) }, onClick = { model.pick(server) },
                    modifier = (if (index == 0) Modifier.focusRequester(first) else Modifier)
                        .focusProperties { if (index == 0) up = FocusRequester.Cancel }
                        .helps(null, stringResource(R.string.setup_hint_choose)), trailing = { p ->
                    RowValue(Addresses.hostOf(server.address), p)
                    RowChevron(p)
                })
            }
        }
    }))
}

/** The Jellyfins a search shows at most: a home has one or two. */
private const val MOST_FOUND = 4

/** The address, typed on the TV. */
@Composable
private fun Typing(model: SetupModel, state: JellyfinState.Typing) {
    var address by remember { mutableStateOf(state.last) }
    val field = remember { FocusRequester() }
    FocusFirst(field)
    StepPage(stringResource(R.string.setup_type_title), eyebrow = yourJellyfin(), body = stringResource(R.string.setup_type_body), buttons = {
        StepButton(stringResource(R.string.setup_connect), Icons.tick, { model.connect(address) }, primary = true)
        StepButton(stringResource(R.string.setup_from_phone), Icons.phone, { model.phone(PhoneAsk.ADDRESS) })
    }) {
        StepField(address, { address = it }, stringResource(R.string.setup_phone_address_label), stringResource(R.string.setup_address_hint),
            field, uri = true, onDone = { model.connect(address) })
    }
}

/**
 * The address or the account from the phone: at the right what its camera reads, and for one that opens the page by hand its
 * address there and here the code it asks for; or why there is no page to open.
 */
@Composable
private fun Phone(model: SetupModel, state: JellyfinState.Phone) {
    val first = remember { FocusRequester() }
    FocusFirst(first)
    val page = state.page
    val here = { if (state.ask == PhoneAsk.ACCOUNT) model.password() else model.type() }
    if (page == null || state.locked) {
        StepPage(stringResource(if (state.locked) R.string.setup_phone_locked_title else R.string.setup_phone_none_title),
            sign = if (state.locked) Icons.lock else Icons.wifi,
            body = stringResource(if (state.locked) R.string.setup_phone_locked_body else R.string.setup_phone_none_body), buttons = {
                if (state.locked) {
                    StepButton(stringResource(R.string.setup_phone_new_page), Icons.restart, { model.phone(state.ask) },
                        Modifier.focusRequester(first), primary = true)
                }
                StepButton(stringResource(R.string.setup_type_here), Icons.keyboard, here,
                    if (state.locked) Modifier else Modifier.focusRequester(first), primary = !state.locked)
            })
        return
    }
    StepPage(stringResource(if (state.ask == PhoneAsk.ACCOUNT) R.string.setup_phone_title_account else R.string.setup_phone_title_address),
        eyebrow = yourJellyfin(), body = stringResource(R.string.setup_phone_body), aside = {
            QrCard(page.url, stringResource(R.string.setup_code_scan), orOpen(page.address))
        }, buttons = {
            StepButton(stringResource(R.string.setup_type_here), Icons.keyboard, here, Modifier.focusRequester(first))
        }) {
        StepCode(page.code, note = stringResource(R.string.setup_phone_waiting))
    }
}

/** Under a phone's picture: the address for one that opens it by hand («o abre 192.168.1.20:8095»). */
@Composable
private fun orOpen(address: String): String = stringResource(R.string.setup_scan_or, address.removePrefix("http://"))

/** A wait with nothing to press: what is happening, and what with ([about]); the page holds the focus, so Back still leaves it. */
@Composable
private fun Waiting(title: String, about: String) {
    val bar = LocalSettingsBar.current
    val page = remember { FocusRequester() }
    FocusFirst(page)
    LaunchedEffect(Unit) { bar.point(null, "") }
    StepPage(title, Modifier.focusRequester(page).focusable(), eyebrow = yourJellyfin())
    PageLoading(true, line = about.ifEmpty { yourJellyfin() })
}

/** What went wrong with the address, and what to do about it. */
@Composable
private fun Problem(model: SetupModel, state: JellyfinState.Problem) {
    val first = remember { FocusRequester() }
    FocusFirst(first)
    val host = Addresses.hostOf(state.address)
    val (title, text) = when (state.trouble) {
        Trouble.INVALID -> R.string.setup_problem_invalid to stringResource(R.string.setup_problem_invalid_body)
        Trouble.OFFLINE -> R.string.setup_problem_offline to stringResource(R.string.setup_problem_offline_body)
        Trouble.NOT_FOUND -> R.string.setup_problem_not_found to stringResource(R.string.setup_problem_not_found_body, host)
        Trouble.NOT_JELLYFIN -> R.string.setup_problem_not_jellyfin to stringResource(R.string.setup_problem_not_jellyfin_body, host)
        Trouble.INSECURE -> R.string.setup_problem_insecure to stringResource(R.string.setup_problem_insecure_body)
        Trouble.CERTIFICATE -> R.string.setup_problem_certificate to stringResource(R.string.setup_problem_certificate_body, host)
        Trouble.SERVER -> R.string.setup_problem_server to stringResource(R.string.setup_problem_server_body)
    }
    // An address that can never answer has only Cambiar la dirección; the others, Probar otra vez first
    val retry = state.trouble != Trouble.INVALID && state.trouble != Trouble.INSECURE
    StepPage(stringResource(title), sign = signOf(state.trouble), body = text, buttons = {
        if (retry) {
            StepButton(stringResource(R.string.setup_try_again), Icons.restart, { model.connect(state.address) },
                Modifier.focusRequester(first), primary = true)
        }
        StepButton(stringResource(R.string.setup_change_address), Icons.keyboard, model::type,
            if (retry) Modifier else Modifier.focusRequester(first), primary = !retry)
        StepButton(stringResource(R.string.setup_from_phone), Icons.phone, { model.phone(PhoneAsk.ADDRESS) })
    })
}

private fun signOf(trouble: Trouble): ImageVector = when (trouble) {
    Trouble.OFFLINE -> Icons.wifi
    Trouble.INVALID, Trouble.NOT_JELLYFIN -> Icons.globe
    Trouble.INSECURE, Trouble.CERTIFICATE -> Icons.shield
    Trouble.NOT_FOUND, Trouble.SERVER -> Icons.cloud
}

/**
 * Quick Connect, the step the board draws: the code over the bar of its life, its other ways in, and at the right Jellyfin's
 * own page for it on the phone, the code already there; until the code comes, the wait in its place.
 */
@Composable
private fun Code(model: SetupModel, state: JellyfinState.Code) {
    val first = remember { FocusRequester() }
    FocusFirst(first, state.expired)
    if (state.expired) {
        StepPage(stringResource(R.string.setup_code_expired_title), sign = Icons.clock,
            body = stringResource(R.string.setup_code_expired_body), buttons = {
                StepButton(stringResource(R.string.setup_new_code), Icons.restart, model::quickConnect, Modifier.focusRequester(first), primary = true)
                OtherWays(model)
            })
        return
    }
    val code = state.code
    val life = rememberLife(state.expiresAt, QuickConnect.CODE_LIFE_MS, model::now)
    StepPage(stringResource(R.string.setup_code_title), eyebrow = yourJellyfin(), body = stringResource(R.string.setup_code_body), aside = {
        if (code != null) {
            Appear {
                QrCard(Addresses.quickConnect(state.server.base, code), stringResource(R.string.setup_code_phone),
                    stringResource(R.string.setup_code_scan))
            }
        }
    }, buttons = { OtherWays(model, Modifier.focusRequester(first)) }) {
        Crossfade(code, Modifier.height(StepGrid.CODE_H.dp), Motion.fade(), label = "code") { shown ->
            if (shown == null) {
                Box(Modifier.fillMaxSize(), Alignment.CenterStart) { WaitCard(stringResource(R.string.setup_code_asking)) }
            } else {
                StepCode(shown, left = { life.left }, trouble = state.trouble, note = when {
                    state.trouble -> stringResource(R.string.setup_code_trouble)
                    life.minutes >= 1 -> stringResource(R.string.setup_code_expires, life.minutes)
                    else -> stringResource(R.string.setup_code_expires_soon)
                })
            }
        }
    }
}

/** The ways in beside Quick Connect: the user and password ([first] its button's own), and another Jellyfin. */
@Composable
private fun OtherWays(model: SetupModel, first: Modifier = Modifier) {
    StepButton(stringResource(R.string.setup_use_password), Icons.users, model::password, first)
    StepButton(stringResource(R.string.setup_other_address), Icons.globe, model::find)
}

/** The user name and password, where Quick Connect is off or not wanted; [SetupModel.PASSWORD_TRIES] wrong ones at most. */
@Composable
private fun Password(model: SetupModel, state: JellyfinState.Password) {
    var user by remember { mutableStateOf(state.user) }
    var password by remember { mutableStateOf("") }
    val userField = remember { FocusRequester() }
    val passwordField = remember { FocusRequester() }
    val first = remember { FocusRequester() }
    FocusFirst(if (state.locked) first else if (state.refused) passwordField else userField)
    if (state.locked) {
        StepPage(stringResource(R.string.setup_password_locked_title), sign = Icons.lock,
            body = stringResource(R.string.setup_password_locked_body), buttons = {
                if (!state.quickOff) {
                    StepButton(stringResource(R.string.setup_use_quick), Icons.shield, model::quickConnect, Modifier.focusRequester(first),
                        primary = true)
                }
                StepButton(stringResource(R.string.setup_other_address), Icons.globe, model::find,
                    if (state.quickOff) Modifier.focusRequester(first) else Modifier, primary = state.quickOff)
            })
        return
    }
    StepPage(stringResource(R.string.setup_password_title), eyebrow = yourJellyfin(), tight = true,
        body = stringResource(if (state.quickOff) R.string.setup_password_body_off else R.string.setup_password_body), buttons = {
            StepButton(stringResource(R.string.setup_sign_in), Icons.user, { model.signIn(user, password) }, primary = true)
            StepButton(stringResource(R.string.setup_from_phone), Icons.phone, { model.phone(PhoneAsk.ACCOUNT) })
            if (!state.quickOff) StepButton(stringResource(R.string.setup_use_quick), Icons.shield, model::quickConnect)
        }) {
        StepField(user, { user = it }, stringResource(R.string.setup_user), "", userField, last = false)
        StepField(password, { password = it }, stringResource(R.string.setup_password), "", passwordField, Modifier.padding(top = Space.S20.dp),
            password = true, onDone = { model.signIn(user, password) })
        SmallNote(stringResource(if (state.refused) R.string.setup_password_refused else R.string.setup_password_warning),
            Modifier.padding(top = Space.S16.dp), trouble = state.refused)
    }
}

/** Signed in: who, and where. */
@Composable
private fun SignedIn(model: SetupModel, state: JellyfinState.SignedIn) {
    val first = remember { FocusRequester() }
    FocusFirst(first)
    val title = if (state.user.isEmpty()) stringResource(R.string.setup_signed_title_plain)
        else stringResource(R.string.setup_signed_title, state.user)
    val server = state.server.info.name.ifEmpty { Addresses.hostOf(state.server.base) }
    StepPage(title, eyebrow = yourJellyfin(), body = stringResource(R.string.setup_signed_body, server), buttons = {
        StepButton(stringResource(R.string.setup_next), Icons.arrowRight, model::keys, Modifier.focusRequester(first), primary = true)
    })
}

/** A run from Ajustes: the Jellyfin Nocte already signs in to. */
@Composable
private fun Current(model: SetupModel, state: JellyfinState.Current) {
    val first = remember { FocusRequester() }
    FocusFirst(first)
    StepPage(stringResource(R.string.setup_current_title), eyebrow = yourJellyfin(), body = stringResource(R.string.setup_current_body, state.host),
        buttons = {
            StepButton(stringResource(R.string.setup_next), Icons.arrowRight, model::keys, Modifier.focusRequester(first), primary = true)
            StepButton(stringResource(R.string.setup_sign_in_again), Icons.user, model::again)
            StepButton(stringResource(R.string.setup_other_address), Icons.globe, model::find)
        })
}

/** The keys, from the phone: each with what it is for and whether it came, and at the right the phone's page and its code. */
@Composable
private fun Keys(model: SetupModel) {
    val first = remember { FocusRequester() }
    FocusFirst(first)
    val config = model.config
    val any = KeyKind.entries.any { it.of(config) != null }
    val page = model.keysPage
    StepPage(stringResource(R.string.setup_keys_title), eyebrow = stringResource(R.string.setup_step_keys),
        body = stringResource(R.string.setup_keys_body), tight = true, aside = {
            if (page != null) {
                QrCard(page.url, stringResource(R.string.setup_code_scan), orOpen(page.address), code = page.code,
                    life = stringResource(R.string.setup_phone_waiting))
            } else if (model.keysLocked) {
                NoQrCard(Icons.lock, stringResource(R.string.setup_keys_locked))
            } else {
                NoQrCard(Icons.wifi, stringResource(R.string.setup_keys_phone_none))
            }
        }, buttons = {
            StepButton(stringResource(if (any) R.string.setup_next else R.string.setup_not_now),
                if (any) Icons.arrowRight else Icons.clock, model::toTrakt, Modifier.focusRequester(first), primary = true)
            if (model.keysLocked) StepButton(stringResource(R.string.setup_phone_new_page), Icons.restart, model::keysAgain)
        }) {
        Lines {
            for (kind in KeyKind.entries) {
                val has = kind.of(config) != null
                // OpenSubtitles' account beside its key
                val account = kind == KeyKind.OPENSUBTITLES && config?.openSubtitlesUser != null
                StepLine(iconOf(kind), stringResource(nameOf(kind)), stringResource(useOf(kind)), state = stringResource(when {
                    kind in model.freshKeys -> R.string.setup_key_new
                    has && account -> R.string.setup_key_account
                    has -> R.string.setup_key_set
                    else -> R.string.setup_key_missing
                }), done = has)
            }
        }
    }
}

private fun iconOf(kind: KeyKind): ImageVector = when (kind) {
    KeyKind.TMDB -> Icons.film
    KeyKind.GEMINI -> Icons.spark
    KeyKind.TRAKT -> Icons.sync
    KeyKind.OPENSUBTITLES -> Icons.subs
}

@StringRes
private fun nameOf(kind: KeyKind): Int = when (kind) {
    KeyKind.TMDB -> R.string.setup_key_tmdb
    KeyKind.GEMINI -> R.string.setup_key_gemini
    KeyKind.TRAKT -> R.string.setup_key_trakt
    KeyKind.OPENSUBTITLES -> R.string.setup_key_opensubtitles
}

@StringRes
private fun useOf(kind: KeyKind): Int = when (kind) {
    KeyKind.TMDB -> R.string.setup_key_tmdb_for
    KeyKind.GEMINI -> R.string.setup_key_gemini_for
    KeyKind.TRAKT -> R.string.setup_key_trakt_for
    KeyKind.OPENSUBTITLES -> R.string.setup_key_opensubtitles_for
}

/** A step's lines ([StepLine]), one under the other. */
@Composable
private fun Lines(content: @Composable () -> Unit) =
    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(StepGrid.LINES_GAP.dp)) { content() }

/**
 * Trakt (Kodyfin's wizard's Trakt step): with the app's Client ID (the keys' step), Conectar opens Ajustes › Trakt's own
 * dialog over the wizard ([onConnect], [asking]): the code to type at Trakt's address, polled until it is approved. Connected,
 * whether to sync what is watched both ways, asked once (Ajustes › Trakt keeps the switch). Without the Client ID it says
 * where it goes, and Seguir. Everything here is Ajustes › Trakt's too, for later.
 */
@Composable
private fun TraktStep(model: SetupModel, asking: Boolean, onConnect: () -> Unit) {
    val context = LocalContext.current
    val trakt = remember { NocteApp.of(context).trakt }
    val first = remember { FocusRequester() }
    val shown = remember(trakt.version, model.config) { trakt.shown() }
    // The first button whenever the state changes, and back from the dialog
    LaunchedEffect(shown.state, asking) {
        if (asking) return@LaunchedEffect
        awaitFrame()
        runCatching { first.requestFocus() }
    }
    val line = stringResource(R.string.setup_step_trakt)
    when (shown.state) {
        TraktShown.State.NO_APP -> StepPage(stringResource(R.string.setup_trakt_title), eyebrow = line,
            body = stringResource(R.string.setup_trakt_no_app), buttons = {
                StepButton(stringResource(R.string.setup_next), Icons.arrowRight, model::toPhone, Modifier.focusRequester(first), primary = true)
            })
        TraktShown.State.NONE, TraktShown.State.LOST -> StepPage(stringResource(R.string.setup_trakt_title), eyebrow = line,
            body = stringResource(R.string.setup_trakt_body), buttons = {
                StepButton(stringResource(R.string.setup_trakt_connect), Icons.sync, onConnect, Modifier.focusRequester(first), primary = true)
                StepButton(stringResource(R.string.setup_not_now), Icons.clock, model::toPhone)
            })
        TraktShown.State.CONNECTED -> {
            val who = if (shown.name.isEmpty()) stringResource(R.string.setup_trakt_account_plain)
                else stringResource(R.string.setup_trakt_account, shown.name)
            StepPage(stringResource(R.string.setup_trakt_connected_title), eyebrow = line,
                body = who + " " + stringResource(if (shown.sync) R.string.setup_trakt_syncing else R.string.setup_trakt_sync_question),
                buttons = {
                    if (shown.sync) {
                        StepButton(stringResource(R.string.setup_next), Icons.arrowRight, model::toPhone, Modifier.focusRequester(first),
                            primary = true)
                    } else {
                        // The household's yes turns the switch on: what Trakt watched comes to Jellyfin, and the other way
                        StepButton(stringResource(R.string.setup_trakt_sync_yes), Icons.sync, {
                            trakt.setSync(true)
                            model.toPhone()
                        }, Modifier.focusRequester(first), primary = true)
                        StepButton(stringResource(R.string.setup_not_now), Icons.clock, model::toPhone)
                    }
                })
        }
    }
}

/**
 * El móvil (Kodyfin's wizard ended on its Mando en el móvil): what Nocte en el móvil does, and at the right what the phone's
 * camera reads, which pairs it, with the address and the code for a phone that types them; a phone paired here says so. A code
 * opens as the step shows and closes as it goes, as in Ajustes › Nocte en el móvil, where it stays.
 */
@Composable
private fun PhoneStep(model: SetupModel) {
    val first = remember { FocusRequester() }
    FocusFirst(first)
    val state by PhoneService.state.collectAsState()
    // A phone paired while the step shows: the count from when it opened
    val before = remember { state.paired }
    DisposableEffect(Unit) {
        PhoneService.pair()
        onDispose { PhoneService.stopPairing() }
    }
    // A code that ran out (its ten minutes) gives way to a new one
    LaunchedEffect(Unit) {
        while (true) {
            delay(5_000)
            PhoneService.keepPairing()
        }
    }
    val paired = state.paired > before
    StepPage(stringResource(R.string.setup_phone_step_title), eyebrow = stringResource(R.string.section_phone),
        body = stringResource(R.string.setup_phone_step_body), tight = true, aside = { PairCard(state, paired) }, buttons = {
            StepButton(stringResource(if (paired) R.string.setup_next else R.string.setup_not_now),
                if (paired) Icons.arrowRight else Icons.clock, model::toDone, Modifier.focusRequester(first), primary = true)
        }) {
        Lines {
            StepLine(Icons.phone, stringResource(R.string.setup_phone_step_remote), stringResource(R.string.setup_phone_step_remote_for))
            StepLine(Icons.keyboard, stringResource(R.string.setup_phone_step_type), stringResource(R.string.setup_phone_step_type_for))
            StepLine(Icons.share, stringResource(R.string.setup_phone_step_send), stringResource(R.string.setup_phone_step_send_for))
        }
    }
}

/** What pairs a phone (board 14's card): its camera's picture, the address and the code to type, their life; or why there is none. */
@Composable
private fun PairCard(state: PhoneState, paired: Boolean) {
    val url = PhoneService.pairingUrl(state)
    when {
        paired -> NoQrCard(Icons.phone, stringResource(R.string.setup_phone_step_paired))
        !PhoneService.on -> NoQrCard(Icons.phone, stringResource(R.string.setup_phone_step_off))
        state.locked -> NoQrCard(Icons.lock, stringResource(R.string.setup_phone_step_locked))
        state.address == null -> NoQrCard(Icons.wifi, stringResource(R.string.setup_phone_step_no_network))
        url != null -> {
            val life = rememberLife(state.until, PhoneServer.PAIRING_MS, System::currentTimeMillis)
            QrCard(url, stringResource(R.string.setup_code_scan), orOpen(state.address), code = state.code, left = { life.left },
                life = if (life.minutes >= 1) stringResource(R.string.setup_phone_expires, life.minutes)
                    else stringResource(R.string.setup_phone_expires_soon))
        }
    }
}

/** Listo: where Nocte signs in, and with which keys, how each step went at the right; Ir a Inicio. */
@Composable
private fun Done(model: SetupModel, onDone: () -> Unit) {
    val first = remember { FocusRequester() }
    FocusFirst(first)
    val config = model.config
    val user = model.signedIn?.user.orEmpty()
    val server = jellyfinName(model)
    val names = KeyKind.entries.filter { it.of(config) != null }.map { stringResource(nameOf(it)) }
    // Without Jellyfin (Fuentes): what Inicio brings instead, or that nothing is on
    val brought = sourcesPhrase()
    val text = when {
        !Sources.on(Source.JELLYFIN) ->
            if (brought == null) stringResource(R.string.setup_done_nothing) else stringResource(R.string.setup_done_without, brought)
        else -> (if (user.isEmpty()) stringResource(R.string.setup_done_body_plain, server)
            else stringResource(R.string.setup_done_body, server, user)) + " " +
            (if (names.isEmpty()) stringResource(R.string.setup_done_no_keys) else stringResource(R.string.setup_done_keys, names.joinToString(", ")))
    }
    StepPage(stringResource(R.string.setup_done_title), eyebrow = stringResource(R.string.setup_step_done), body = text,
        aside = { Recap(model) }, buttons = {
            StepButton(stringResource(R.string.setup_go_home), Icons.home, onDone, Modifier.focusRequester(first), primary = true)
        })
}

/** The Jellyfin Nocte signs in to, by its name once it has one, else by its address. */
private fun jellyfinName(model: SetupModel): String =
    model.signedIn?.server?.info?.name?.ifEmpty { null } ?: model.config?.server?.let(Addresses::hostOf).orEmpty()

/** How each step went, in a card: done in the accent, or left for Ajustes. With Jellyfin off its steps say so in one line. */
@Composable
private fun Recap(model: SetupModel) {
    val context = LocalContext.current
    val phone by PhoneService.state.collectAsState()
    val later = stringResource(R.string.setup_step_later)
    StepCard(start = true) {
        Lines {
            StepLine(Icons.palette, stringResource(R.string.setup_look), lookTitle(LocalLook.current), done = true)
            val on = EDITION_SOURCES.count { Sources.on(it) }
            StepLine(Icons.sliders, stringResource(R.string.setup_step_sources),
                stringResource(R.string.setup_step_sources_done, on, EDITION_SOURCES.size), done = on > 0)
            if (Sources.on(Source.JELLYFIN)) {
                StepLine(Icons.film, yourJellyfin(), jellyfinName(model), done = true)
                val keys = KeyKind.entries.count { it.of(model.config) != null }
                StepLine(Icons.lock, stringResource(R.string.setup_step_keys),
                    if (keys > 0) stringResource(R.string.setup_step_keys_done, keys, KeyKind.entries.size) else later, done = keys > 0)
                val trakt = remember { NocteApp.of(context).trakt }
                val connected = remember(trakt.version) { trakt.shown().state == TraktShown.State.CONNECTED }
                StepLine(Icons.sync, stringResource(R.string.setup_step_trakt),
                    if (connected) stringResource(R.string.setup_step_trakt_done) else later, done = connected)
            } else {
                StepLine(Icons.film, yourJellyfin(), stringResource(R.string.setup_step_jellyfin_off))
            }
            StepLine(Icons.phone, stringResource(R.string.setup_step_phone),
                if (phone.paired > 0) stringResource(R.string.setup_step_phone_done) else later, done = phone.paired > 0)
        }
    }
}
