package com.nocte.tv.ui.look

import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.foundation.layout.size
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Nocte's icons: Phosphor's fill weight, one solid set everywhere (MIT licence: assets/licenses/Phosphor-MIT.txt,
 * credited in Ajustes' Acerca de; the household's choice, 28 December 2026: the stroke icons felt «muy by default»).
 * Their paths are made by native/tools/phosphor_icons.py into [Glyphs], each the Phosphor glyph closest in meaning. 28 px
 * in the interface, 22 in footers and pills; never emoji. Drawn white and tinted where they show; a mark given (Mi lista,
 * a rating) is told by its light, not by a hollow icon.
 */
object Icons {
    val search = fill(Glyphs.search)
    /** Ajustes › Trakt: what is watched, both ways. */
    val sync = fill(Glyphs.sync)
    val heart = fill(Glyphs.heart)
    /** The heart of a title kept in Mi lista. */
    val heartFull = fill(Glyphs.heartFull)
    /** Mi lista on a title's page: a bookmark, never like Valorar's heart; a title kept, its button lighter. */
    val bookmark = fill(Glyphs.bookmark)
    /** Ver tráiler (docs/redesign: PersonaFicha's clapperboard). */
    val clap = fill(Glyphs.clap)
    val home = fill(Glyphs.home)
    val live = fill(Glyphs.live)
    /** En directo's Guía (docs/redesign: Directo's i-guide). */
    val guide = fill(Glyphs.guide)
    val film = fill(Glyphs.film)
    val tv = fill(Glyphs.tv)
    val anime = fill(Glyphs.anime)
    val globe = fill(Glyphs.globe)
    val game = fill(Glyphs.game)
    val gear = fill(Glyphs.gear)
    val info = fill(Glyphs.info)
    val cloud = fill(Glyphs.cloud)
    /** Ajustes › Actualizaciones: Nocte's next version, from GitHub. */
    val update = fill(Glyphs.update)
    val spark = fill(Glyphs.spark)
    val star = fill(Glyphs.star)
    val restart = fill(Glyphs.restart)
    val sliders = fill(Glyphs.sliders)
    /** Visto's tick (i-check), and its path for the cards' watched mark, drawn rather than composed (Ficha's seenMark). */
    val check = fill(Glyphs.check)
    /** The tick on a watched title's disc. */
    val seen = fill(Glyphs.seen)
    val chevron = fill(Glyphs.chevron)
    /** Mover: an arrow up beside one down (Ajustes › Inicio's rows). */
    val reorder = fill(Glyphs.reorder)
    val layers = fill(Glyphs.layers)
    val eye = fill(Glyphs.eye)
    /** Ocultar a channel (Editar canales). */
    val hidden = fill(Glyphs.hidden)
    /** Editar canales. */
    val edit = fill(Glyphs.edit)
    /** How many channels the guide shows at once. */
    val rows = fill(Glyphs.rows)
    val palette = fill(Glyphs.palette)
    val mic = fill(Glyphs.mic)
    val erase = fill(Glyphs.erase)
    val user = fill(Glyphs.user)
    val play = fill(Glyphs.play)

    // The player (docs/redesign: Reproductor's pills and ReproductorAudio's rows)
    val pause = fill(Glyphs.pause)
    val subs = fill(Glyphs.subs)
    val list = fill(Glyphs.list)
    /** Capítulos, beside Episodios' list: the parts of what plays, as numbered lines (Phosphor's list-numbers). */
    val chapters = fill(Glyphs.chapters)
    val users = fill(Glyphs.users)
    val skip = fill(Glyphs.skip)
    // Episodios' season pill and Info's rows (docs/redesign: i-chev, i-audio, i-clock)
    val chevronDown = fill(Glyphs.chevronDown)
    val chevronLeft = fill(Glyphs.chevronLeft)
    /** The remote's arrows: a key hint's ([KeyCaps]) and the way back's ([BackPill]). */
    val arrowLeft = fill(Glyphs.arrowLeft)
    val arrowRight = fill(Glyphs.arrowRight)
    val arrowUp = fill(Glyphs.arrowUp)
    val arrowDown = fill(Glyphs.arrowDown)
    val audio = fill(Glyphs.audio)
    val clock = fill(Glyphs.clock)
    val tick = fill(Glyphs.tick)
    /** Próximamente's day (docs/redesign: InicioProximamente, i-cal). */
    val calendar = fill(Glyphs.calendar)
    /** Te avisamos (docs/redesign: InicioProximamente, i-bell). */
    val bell = fill(Glyphs.bell)
    /** Partidas and Guardar partida (docs/redesign: Juegos, i-save). */
    val save = fill(Glyphs.save)
    /** Salir del juego: a door left. */
    val exit = fill(Glyphs.exit)
    /** Eliminar a game from the TV. */
    val trash = fill(Glyphs.trash)

    // The rest of the board (Iconos), each named by what it means there
    /** Me gusta, No me gusta and Me encanta (ReproductorFinal's ratings, a page's Valorar). */
    val thumb = fill(Glyphs.thumb)
    val thumbDown = fill(Glyphs.thumbDown)
    val love = fill(Glyphs.love)
    /** Añadir and Cerrar. */
    val plus = fill(Glyphs.plus)
    val close = fill(Glyphs.close)
    /** ¿Quién es este?: someone, and a lens on someone else. */
    val who = fill(Glyphs.who)
    /** The TV's own: Red, Bluetooth, Entrada, Volumen, Barra de sonido (PanelRapido, Ajustes' Sonido). */
    val wifi = fill(Glyphs.wifi)
    val bluetooth = fill(Glyphs.bluetooth)
    val input = fill(Glyphs.input)
    val volume = fill(Glyphs.volume)
    val soundbar = fill(Glyphs.soundbar)
    /** Móvil, Aplicaciones, Filtros, Ordenar, Teclado. */
    val phone = fill(Glyphs.phone)
    val grid = fill(Glyphs.grid)
    val filter = fill(Glyphs.filter)
    val sort = fill(Glyphs.sort)
    val keyboard = fill(Glyphs.keyboard)
    /** Solo 4K (a grid's filter) and a copy's definition: high definition. */
    val hd = fill(Glyphs.hd)
    /** Racha (Tu resumen's days in a row) and Apagar; Partidas is Juegos' save, above. */
    val flame = fill(Glyphs.flame)
    val power = fill(Glyphs.power)
    /** What is connected (Panel rápido): some headphones, and a battery by how full it is. */
    val headphones = fill(Glyphs.headphones)
    val battery = fill(Glyphs.battery)
    val batteryHalf = fill(Glyphs.batteryHalf)
    val batteryLow = fill(Glyphs.batteryLow)
    /** Privado, Privacidad, Lugar, Compartir. */
    val lock = fill(Glyphs.lock)
    val shield = fill(Glyphs.shield)
    val pin = fill(Glyphs.pin)
    val share = fill(Glyphs.share)

    // The sky beside the clock (docs/redesign: .clock .wx, the cloud above), one per kind of sky
    val sun = fill(Glyphs.sun)
    val moon = fill(Glyphs.moon)
    val cloudSun = fill(Glyphs.cloudSun)
    val cloudMoon = fill(Glyphs.cloudMoon)
    val fog = fill(Glyphs.fog)
    val drizzle = fill(Glyphs.drizzle)
    val rain = fill(Glyphs.rain)
    val heavyRain = fill(Glyphs.heavyRain)
    /** El tiempo's mini app: the wind, the humidity, the sun's rise; and Mi lista's «Elige por mí». */
    val wind = fill(Glyphs.wind)
    val drop = fill(Glyphs.drop)
    val dice = fill(Glyphs.dice)
    val snow = fill(Glyphs.snow)
    val storm = fill(Glyphs.storm)
    /** What each genre is told by ([GenreArt]). */
    val ghost = fill(Glyphs.ghost)
    val saucer = fill(Glyphs.saucer)
    val compass = fill(Glyphs.compass)
    val brush = fill(Glyphs.brush)
    val medal = fill(Glyphs.medal)
    val maskHappy = fill(Glyphs.maskHappy)
    val maskSad = fill(Glyphs.maskSad)
    val trophy = fill(Glyphs.trophy)
    val fingerprint = fill(Glyphs.fingerprint)
    val binoculars = fill(Glyphs.binoculars)
    val chats = fill(Glyphs.chats)
    val family = fill(Glyphs.family)
    val wand = fill(Glyphs.wand)
    val castle = fill(Glyphs.castle)
    val detective = fill(Glyphs.detective)
    val notes = fill(Glyphs.notes)
    val newspaper = fill(Glyphs.newspaper)
    val camera = fill(Glyphs.camera)
    val eyes = fill(Glyphs.eyes)
    val heartBreak = fill(Glyphs.heartBreak)
    val hat = fill(Glyphs.hat)
    val bolt = fill(Glyphs.bolt)

    /** A glyph's paths ([Glyphs], on Phosphor's 256 grid) filled white, 24 dp. */
    private fun fill(paths: String): ImageVector {
        val builder = ImageVector.Builder(defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 256f, viewportHeight = 256f)
        for (data in paths.split('|')) builder.addPath(PathParser().parsePathString(data).toNodes(), fill = SolidColor(Color.White))
        return builder.build()
    }
}

@Composable
fun Icon(icon: ImageVector, color: Color, size: Dp = 28.dp, modifier: Modifier = Modifier) {
    Image(rememberVectorPainter(icon), contentDescription = null, colorFilter = ColorFilter.tint(color),
        modifier = modifier.size(size))
}

/**
 * [Icon] in a colour read as it draws ([color]): a focus's glide redraws it and composes nothing. Fitted whole and centred
 * in its [size], as [Icon]'s picture is.
 */
@Composable
fun Icon(icon: ImageVector, color: () -> Color, size: Dp = 28.dp, modifier: Modifier = Modifier) {
    val painter = rememberVectorPainter(icon)
    Spacer(modifier.size(size).drawBehind {
        val own = painter.intrinsicSize
        val scale = minOf(this.size.width / own.width, this.size.height / own.height)
        val drawn = Size(own.width * scale, own.height * scale)
        translate((this.size.width - drawn.width) / 2, (this.size.height - drawn.height) / 2) {
            with(painter) { draw(drawn, colorFilter = ColorFilter.tint(color())) }
        }
    })
}
