package com.nocte.tv.music

import android.content.Context
import com.nocte.tv.Out
import com.nocte.tv.ui.InicioShelf
import com.nocte.tv.ui.ShelfItem
import com.nocte.tv.ui.look.CardShape
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch

/**
 * Inicio's Seguir escuchando (ui/InicioShelves.kt) from YouTube Music: the household's recent albums, playlists and mixes
 * ([MusicRecent]: Nocte's plays first, then YouTube Music's Escuchar de nuevo), their covers square and whole on the
 * row's cards (CardShape.COVER, the household's wish, 9 December 2026: "como son carátulas se verían mucho mejor") and
 * cut to 16:9 for the hero's light; OK plays one from its start; the row rises while music plays. MainActivity wires it in
 * as the app starts (`InicioShelves.listening = MusicShelf`).
 */
object MusicShelf : InicioShelf {
    private val scope = MainScope()

    /** The pick whose songs are being asked for, and its key. */
    private var asking: Job? = null
    private var asked: String? = null

    /** What the row last listed, by key, for OK. */
    @Volatile
    private var listed: Map<String, RecentMusic> = emptyMap()

    override suspend fun recent(context: Context): List<ShelfItem> {
        val recent = MusicRecent.load(context)
        listed = recent.associateBy { it.id }
        // The lines without the account's own name, as Música's (AccountWords)
        AccountName.learn(context)
        val name = AccountName.current
        return recent.map { item ->
            ShelfItem(item.id, item.title, AccountWords.line(item.subtitle, name).takeIf { it.isNotEmpty() },
                art = MusicParse.sized(item.artwork, CardShape.COVER.w), backdrop = MusicParse.sizedWide(item.artwork, 1920, 1080),
                playedAt = item.playedAt)
        }
    }

    override fun open(context: Context, item: ShelfItem) {
        val recent = listed[item.key] ?: return
        // Pressed again while its songs come: the same ask goes on; another one takes its place
        if (asking?.isActive == true && asked == item.key) return
        asking?.cancel()
        asked = item.key
        MusicHub.asking()
        asking = scope.launch {
            // Played from the row, it comes first in it too, as Inicio shows again
            if (MusicRecent.play(context, recent)) MusicRecent.played(context, recent)
            else {
                Out.i("music: a recent listen did not start")
                MusicHub.askedInVain()
            }
        }
    }

    override fun active(): Boolean = MusicHub.playing

    override val version: Int get() = MusicRecent.version
}
