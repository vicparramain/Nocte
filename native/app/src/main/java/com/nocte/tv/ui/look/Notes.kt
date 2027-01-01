package com.nocte.tv.ui.look

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/*
 * What Nocte says by itself, one piece each for the whole app (Brisa's board 22; the household's «componentes reutilizables
 * SIEMPRE»): the note at the screen's foot ([FootNote]: what came of a press, with the key that takes it back where one
 * does), and the notice ([NoticeCard]: what comes to the household unasked, a reminder's programme or an episode that
 * reached Nocte). Both float ([Modifier.glass]'s panel over [Lift.E3]) over a page as over the video, solid in Noche and in
 * Día, and both tell their keys as the boards do, each a cap ([KeyCaps]). A screen asks for them, never draws its own.
 */

/**
 * The note (board 22, «nota · al pie»): one line at the screen's foot, 76 high, its [icon] in the accent's tile, its [text],
 * and at its right the [keys] it takes («OK Deshacer»), only where they do something. It never takes the focus, and goes by
 * itself: [com.nocte.tv.ui.CardMenus.say] shows it over every screen, its host fading it in and out ([modifier]).
 */
@Composable
fun FootNote(text: String, modifier: Modifier = Modifier, icon: ImageVector = Icons.info, keys: String? = null) {
    Row(modifier
        .widthIn(max = NOTE_MOST.dp)
        .height(NOTE_H.dp)
        .glass(NOTE_RADIUS.dp)
        .padding(start = Space.S16.dp, end = Space.S28.dp), verticalAlignment = Alignment.CenterVertically) {
        SignFace(icon, NOTE_SIGN, NOTE_SIGN_RADIUS, NOTE_SIGN_ICON)
        BasicText(text, Modifier.padding(start = NOTE_GAP.dp).weight(1f, fill = false), style = Type.cardName, maxLines = 1,
            overflow = TextOverflow.Ellipsis)
        if (keys != null) KeyCaps(keys, Modifier.padding(start = (3 * NOTE_GAP).dp))
    }
}

/** The note's height, its corners, and the gap between its parts (three of them before its keys). */
const val NOTE_H = 76
private const val NOTE_RADIUS = 18
private const val NOTE_GAP = 18
/** Its icon's tile: its side, its corners and its icon. */
private const val NOTE_SIGN = 46
private const val NOTE_SIGN_RADIUS = 12
private const val NOTE_SIGN_ICON = 26
/** The widest a note runs, its words cut past it: the screen between its gutters. */
private const val NOTE_MOST = PageGrid.W - 2 * PageGrid.GUTTER

/** What says what a note is about: [icon] in the accent on a tile of the accent's breath, [side] wide. */
@Composable
private fun SignFace(icon: ImageVector, side: Int, radius: Int, glyph: Int) {
    Box(Modifier.size(side.dp).drawBehind {
        drawRoundRect(Brisa.accent, cornerRadius = CornerRadius(radius.dp.toPx()), alpha = SIGN_BREATH)
    }, contentAlignment = Alignment.Center) { Icon(icon, { Brisa.accent }, glyph.dp) }
}

/** The accent's strength under a sign (the boards' color-mix at 18 %). */
private const val SIGN_BREATH = .18f

/** The shape of a notice's picture, whole in it, never cut to another: a title's poster, or a still and a channel's face. */
enum class NoticeArt(val w: Int, val h: Int) {
    /** Board 22's own: 2:3. */
    POSTER(112, 168),
    /** 16:9, for a programme, a channel and a title with a still alone: as wide as its words leave it. */
    STILL(192, 108),
}

/**
 * The notice (board 22, «aviso»): 640 wide, its picture whole at its left ([art] in [shape]; none, its [icon]'s tile), then
 * what it is in the accent's capitals ([eyebrow]), its [name], a [line] saying more, and the [keys] it takes («OK Ver ahora ·
 * Atrás Ahora no»): it has no buttons, its two keys are its two answers, taken by whatever shows it (ui/Reminder.kt).
 */
@Composable
fun NoticeCard(eyebrow: String, name: String, line: String?, keys: String, modifier: Modifier = Modifier,
               icon: ImageVector = Icons.bell, shape: NoticeArt? = null, art: @Composable BoxScope.() -> Unit = {}) {
    val look = LocalLook.current
    val words = remember(look) { inter(26, 680, look.text, line = CARD_NAME_H) }
    Row(modifier
        .width(NOTICE_W.dp)
        .glass(NOTICE_RADIUS.dp)
        .padding(NOTICE_PAD.dp), verticalAlignment = Alignment.CenterVertically) {
        if (shape != null) {
            Box(Modifier.size(shape.w.dp, shape.h.dp).drawWithContent {
                val r = NOTICE_ART_RADIUS.dp.toPx()
                cardRest(r)
                drawContent()
                cardRim(r)
            }.picture(NOTICE_ART_RADIUS.dp), content = art)
        } else SignFace(icon, NOTICE_SIGN, NOTICE_SIGN_RADIUS, NOTICE_SIGN / 2)
        Column(Modifier.padding(start = Space.S24.dp, top = NOTICE_WORDS_IN.dp).weight(1f)) {
            Eyebrow(eyebrow, title = true)
            BasicText(name, Modifier.padding(top = NOTICE_NAME_GAP.dp), style = words, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!line.isNullOrEmpty()) {
                BasicText(line, Modifier.padding(top = NOTICE_LINE_GAP.dp), style = Type.note, maxLines = 2,
                    overflow = TextOverflow.Ellipsis)
            }
            KeyCaps(keys, Modifier.padding(top = NOTICE_KEYS_GAP.dp))
        }
    }
}

/** The notice's width, its corners and its room round what it holds. */
const val NOTICE_W = 640
private const val NOTICE_RADIUS = 24
private const val NOTICE_PAD = 22
/** Its picture's corners, and the tile of one with no picture (board 28's: 88 round 22, its icon half as wide). */
private const val NOTICE_ART_RADIUS = 12
private const val NOTICE_SIGN = 88
private const val NOTICE_SIGN_RADIUS = 22
/** Its words: down from the picture's top, between the name and its line, over the name, and over the keys. */
private const val NOTICE_WORDS_IN = 6
private const val NOTICE_LINE_GAP = 3
private const val NOTICE_NAME_GAP = 6
private const val NOTICE_KEYS_GAP = 18

/**
 * A quiet line of help inside a surface (what a code or a field is for, how a search goes, a dialog's last word): on [lines]
 * at most, in the danger's tone while there is [trouble].
 */
@Composable
fun SmallNote(text: String, modifier: Modifier = Modifier, trouble: Boolean = false, lines: Int = 2) = if (namesKeys(text)) KeyCaps(text, modifier)
else BasicText(text, modifier,
    style = Type.note, color = { if (trouble) Brisa.look.danger else Brisa.look.meta }, maxLines = lines,
    overflow = TextOverflow.Ellipsis)
