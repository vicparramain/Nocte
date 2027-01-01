package com.nocte.tv.ui.look

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/*
 * A person's head, and the window of a title that has only its poster (Brisa's stage 1: board 20's round face, the ficha's
 * words, the framed window). Someone's page (ui/Persona.kt) and the titles of their career nobody can watch
 * (ui/PersonaFicha.kt) are made of them.
 */

/** Where a person's head stands, in board pixels: who they are at the left, their life at the right, with no artwork. */
object PersonHead {
    /** Its first line, the way back: a button centred on the status corner's own line. */
    const val BACK_TOP = PageGrid.CLOCK_TOP + (Corner.H - BUTTON_H) / 2
    /** The photo's and the words' top, and the photo across. */
    const val TOP = 148
    const val PHOTO = 200
    /** From the photo to the words, and the words' width; then their life's, to the page's right margin. */
    const val WORDS_X = PHOTO + Space.S32
    const val WORDS_W = 592
    const val LIFE_X = WORDS_X + WORDS_W + 72
    /** The head's foot, whatever its words: nothing under it moves as they come. */
    const val FOOT = 436
    /** The lines of their life, over «Leer más» where there is more. */
    const val LIFE_LINES = 5
}

/**
 * A person's head (board 20's face, the ficha's words): their round [photo] at rest, 200 across; beside it what they do in
 * the accent's capitals ([eyebrow]), their [name] on two lines at most and their [facts] (when and where they were born);
 * at the right, where the artwork was, their [life] under its own name ([lifeName]), [more] under it only where it is cut
 * («Leer más»; the household, 30 December 2026: «podrías poner ahí la biografía y rellenar ese espacio»). The eyebrow's and the facts' room is kept while they are still to come ([waiting]); what comes after the page's words
 * ([shown]) fades in where it stands.
 */
@Composable
fun PersonHead(name: String, photo: String?, photoSize: Int, eyebrow: String?, facts: String?, lifeName: String, life: String?, waiting: Boolean,
               shown: Boolean, modifier: Modifier = Modifier, more: @Composable () -> Unit) {
    Row(modifier
        .padding(start = PageGrid.GUTTER.dp, top = PersonHead.TOP.dp)
        .height((PersonHead.FOOT - PersonHead.TOP).dp)) {
        Box(Modifier.size(PersonHead.PHOTO.dp).drawWithContent {
            cardRest(size.width / 2)
            drawContent()
        }) {
            PersonPhoto(photo, name, photoSize, photoSize, Modifier.matchParentSize().picture((PersonHead.PHOTO / 2).dp))
        }
        Column(Modifier.padding(start = (PersonHead.WORDS_X - PersonHead.PHOTO).dp).width(PersonHead.WORDS_W.dp)) {
            if (eyebrow != null || waiting) {
                Box(Modifier.heightIn(min = PageGrid.EYEBROW_H.dp)) {
                    if (eyebrow != null) PagePart(shown) { Eyebrow(eyebrow, title = true) }
                }
            }
            BasicText(name, Modifier.padding(top = Space.S4.dp), style = Type.placeTitle, maxLines = 2,
                overflow = TextOverflow.Ellipsis)
            if (facts != null || waiting) {
                Box(Modifier.padding(top = Space.S4.dp).heightIn(min = FACTS_H.dp)) {
                    if (facts != null) PagePart(shown) {
                        BasicText(facts, style = Type.facts, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
        if (life != null) PagePart(shown) {
            Column(Modifier.padding(start = (PersonHead.LIFE_X - PersonHead.WORDS_X - PersonHead.WORDS_W).dp, end = PageGrid.RIGHT.dp)) {
                Box(Modifier.heightIn(min = PageGrid.EYEBROW_H.dp)) { Eyebrow(lifeName) }
                var cut by remember(life) { mutableStateOf(false) }
                BasicText(life, Modifier.padding(top = Space.S8.dp), style = Type.plot, maxLines = PersonHead.LIFE_LINES,
                    overflow = TextOverflow.Ellipsis, onTextLayout = { cut = it.hasVisualOverflow })
                if (cut) Box(Modifier.padding(top = Space.S16.dp)) { more() }
            }
        }
    }
}

/** The facts' line ([Type.facts]'s). */
private const val FACTS_H = 34

/**
 * The head's window for a title with a poster alone: the poster whole, 2:3, as high as the window, its right edge where the
 * window's is, with the window's rim, depth and light ([ArtWindowFrame]). Never cropped to 16:9.
 */
@Composable
fun SpotlightPoster(modifier: Modifier = Modifier, picture: @Composable BoxScope.() -> Unit) {
    val w = ArtWindow.H * 2 / 3
    val x = PageGrid.W - PageGrid.RIGHT - w
    ArtSpill({ Brisa.art }, x = x, w = w)
    ArtWindowFrame({ Brisa.art }, modifier, x = x, w = w, content = picture)
}
