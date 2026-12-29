package com.nocte.tv.dev

import android.content.Context
import android.os.Bundle
import com.nocte.tv.Out
import com.nocte.tv.NocteApp
import com.nocte.tv.music.MusicException
import com.nocte.tv.music.MusicParse
import com.nocte.tv.music.MusicStore
import com.nocte.tv.music.MusicTube
import kotlinx.coroutines.runBlocking
import java.io.File

/**
 * YouTube Music's pages as the household's account sees them, for the PC to study a page before Nocte reads it (the
 * pódcasts of 10 December 2026): `content call --uri content://com.nocte.os.dev --method music --arg probe` asks each
 * page of [PAGES] by browse, the read Música makes, and keeps its answer whole in Nocte's own folder on the TV
 * (Android/data/com.nocte.os/files/probe/, which adb pulls and no other app reads), the folder emptied first; `--arg
 * clean` empties it. Reads alone: nothing is written to the account. The answer and the log say sizes and codes, never
 * what a page holds.
 */
internal object MusicProbe {
    /** Each page's file name and its browse id. */
    private val PAGES = listOf(
        "podcasts" to "FEmusic_non_music_audio",
        "library-podcasts" to "FEmusic_library_non_music_audio_list",
        "library-channels" to "FEmusic_library_non_music_audio_channels_list",
        "new-episodes" to "VLRDPN",
        "later" to "VLSE",
        "home" to "FEmusic_home",
    )

    /** Pages more of the pódcasts' page, as its own token brings them. */
    private const val MORE = 2

    fun call(context: Context, arg: String): Bundle {
        val out = Bundle()
        val folder = File(context.getExternalFilesDir(null), "probe")
        folder.listFiles()?.forEach { it.delete() }
        if (arg != "probe") {
            folder.delete()
            out.putString("probe", "cleaned")
            return out
        }
        folder.mkdirs()
        out.putBoolean("signed", MusicStore.load(context) != null)
        val tube = MusicTube.of(NocteApp.of(context))
        runBlocking {
            for ((name, id) in PAGES) {
                var token: String? = null
                runCatching { tube.browse(id) }
                    .onSuccess { answer ->
                        token = MusicParse.more(answer)
                        out.putString(name, keep(folder, name, answer.apply { remove("responseContext") }.toString()))
                    }
                    .onFailure { out.putString(name, "failed ${(it as? MusicException)?.code ?: it.javaClass.simpleName}") }
                if (name != "podcasts") continue
                for (page in 1..MORE) {
                    val next = token ?: break
                    token = null
                    runCatching { tube.more(next) }
                        .onSuccess { answer ->
                            token = MusicParse.more(answer)
                            out.putString("$name-$page", keep(folder, "$name-$page", answer.apply { remove("responseContext") }.toString()))
                        }
                        .onFailure { out.putString("$name-$page", "failed ${(it as? MusicException)?.code ?: it.javaClass.simpleName}") }
                }
            }
        }
        Out.i("music probe: ${out.size()} answers")
        return out
    }

    private fun keep(folder: File, name: String, text: String): String {
        File(folder, "$name.json").writeText(text)
        return "${text.length} chars"
    }
}
