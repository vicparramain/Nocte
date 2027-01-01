package com.nocte.tv.phone

import androidx.compose.ui.graphics.Color
import com.nocte.tv.ui.look.BrandMark
import com.nocte.tv.ui.look.Look
import java.util.Locale
import kotlin.math.roundToInt

/**
 * The phone's pages in the TV's own look: Brisa's tokens (native/docs/brisa/brisa.py) as the style's variables, taken from the
 * [Look] on the screen, so a phone shows the TV's variant and its accent, whatever its own mode. The pieces made of them are
 * assets/phone/brisa.css, which the wizard's page (setup/PhonePage.kt) carries within itself and Nocte en el móvil's asks for
 * with its own (app.css). Pure: PhoneLookTest.
 */
class PhoneLook(private val look: Look = Look(), private val accent: Color = look.accent) {
    /** Light or dark, for the phone's own controls (its keyboard, its scroll bars). */
    val scheme: String = if (look.light) "light" else "dark"
    /** The ground, for the browser's own bar. */
    val ground: String = css(look.ground)

    /** The variables the pieces are written with. */
    fun tokens(): String {
        val day = look.light
        return ":root{color-scheme:$scheme;--lienzo:${css(look.ground)};--s1:${css(look.panel)};--s2:${css(look.surface)};" +
            "--s2f:${css(look.raised)};--inset:${css(look.inset)};--track:${css(look.track)};--t1:${css(look.text)};--t2:${css(look.body)};" +
            "--t3:${css(look.meta)};--t4:${css(look.quiet)};--pri:${css(look.fill)};--onpri:${css(look.onFill)};" +
            "--danger:${css(look.danger)};--accent:${css(accent)};--edge:${css(look.edge)};--hi:${css(look.hi)};" +
            "--chosen:${css(look.chosenFill)};--chosenline:${css(look.chosenLine)};--glow:${css(accent.copy(alpha = look.glow))};" +
            "--tint:${css(accent.copy(alpha = .14f))};" + (if (day) DAY else NIGHT) + "}\n"
    }

    /** The brand's mark (native/docs/brand/marca.html), drawn in the accent as the TV's screens draw it. */
    fun mark(): String {
        val stops = { list: Array<Pair<Float, Color>> ->
            list.joinToString("") { (at, colour) ->
                "<stop offset=\"${number(at)}\" stop-color=\"${hex(colour)}\" stop-opacity=\"${number(colour.alpha)}\"/>"
            }
        }
        val reach = BrandMark.REACH
        return "<svg class=\"mark\" viewBox=\"${number(BrandMark.BOX_X - ROOM)} ${number(BrandMark.BOX_Y - ROOM)} ${number(BrandMark.BOX + 2 * ROOM)} " +
            "${number(BrandMark.BOX + 2 * ROOM)}\" aria-hidden=\"true\"><defs><radialGradient id=\"halo\" gradientUnits=\"userSpaceOnUse\" " +
            "cx=\"${BrandMark.LIGHT_X}\" cy=\"${BrandMark.LIGHT_Y}\" r=\"$reach\">${stops(BrandMark.haloStops(look.accentNight, look.light))}" +
            "</radialGradient><radialGradient id=\"light\" gradientUnits=\"userSpaceOnUse\" cx=\"${BrandMark.GRADIENT_X}\" " +
            "cy=\"${BrandMark.GRADIENT_Y}\" r=\"${BrandMark.GRADIENT_R}\">" +
            stops(BrandMark.lightStops(look.accentNight, look.accentDay, look.light)) + "</radialGradient></defs>" +
            "<circle cx=\"${BrandMark.LIGHT_X}\" cy=\"${BrandMark.LIGHT_Y}\" r=\"$reach\" fill=\"url(#halo)\"/>" +
            "<circle cx=\"${BrandMark.LIGHT_X}\" cy=\"${BrandMark.LIGHT_Y}\" r=\"${BrandMark.LIGHT_R}\" fill=\"url(#light)\"/>" +
            "<circle cx=\"${BrandMark.NIGHT_X}\" cy=\"${BrandMark.NIGHT_Y}\" r=\"${BrandMark.NIGHT_R}\" fill=\"${hex(BrandMark.NIGHT)}\"/></svg>"
    }

    companion object {
        /** The mark's box with this much of its halo round it, in its board's units. */
        private const val ROOM = 14f

        /** brisa.py's three depths, over Noche and over Día. */
        private const val NIGHT = "--sh1:0 1px 2px rgba(0,0,0,.42),0 4px 12px rgba(0,0,0,.26);" +
            "--sh2:0 2px 4px rgba(0,0,0,.36),0 12px 26px rgba(0,0,0,.42),0 30px 64px rgba(0,0,0,.46)"
        private const val DAY = "--sh1:0 1px 2px rgba(16,24,40,.07),0 3px 10px rgba(16,24,40,.07);" +
            "--sh2:0 2px 4px rgba(16,24,40,.07),0 12px 28px rgba(16,24,40,.13),0 30px 66px rgba(16,24,40,.17)"

        private fun byte(part: Float) = (part * 255).roundToInt()
        private fun number(value: Float) = String.format(Locale.ROOT, "%.3f", value).trimEnd('0').trimEnd('.')

        internal fun hex(colour: Color) = String.format(Locale.ROOT, "#%02X%02X%02X", byte(colour.red), byte(colour.green), byte(colour.blue))

        /** A colour as the style writes it: six digits, or its four parts where it lets something through. */
        internal fun css(colour: Color) = if (colour.alpha >= .999f) hex(colour)
            else "rgba(${byte(colour.red)},${byte(colour.green)},${byte(colour.blue)},${number(colour.alpha)})"
    }
}
